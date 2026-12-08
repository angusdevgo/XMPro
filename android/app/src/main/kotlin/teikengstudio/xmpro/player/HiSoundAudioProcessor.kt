package teikengstudio.xmpro.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Software PCM DSP processor inspired by Ximalaya's HiSound audio pipeline
 * (multi-band biquad EQ, HiBass, Mid/Side + Haas spatializer, FDN reverb,
 * RMS dynamic range compressor, and soft limiter).
 *
 * Runs directly inside Media3's AudioSink so every preset works identically
 * across all Android devices/ROMs regardless of OEM audiofx HAL restrictions,
 * and switches in real time (~20ms) without rebuilding the player.
 */
class HiSoundAudioProcessor : BaseAudioProcessor() {

    @Volatile
    private var desiredState: EffectState = EffectState()

    private var appliedPreset: EffectPreset = EffectPreset.Off
    private var appliedStrength: Int = -1
    private var sampleRate: Int = 44100
    private var channelCount: Int = 2

    // Up to 4 cascaded biquad filters per channel (L=0, R=1).
    private val filters = Array(4) { BiquadFilter() }
    private var activeFilterCount = 0

    // Stereo Haas / decorrelation short delay (~11ms) for spatial width.
    private var haasBuf = FloatArray(1)
    private var haasPos = 0

    // 4-line Feedback Delay Network (FDN) reverb.
    private var revBuf0 = FloatArray(1)
    private var revBuf1 = FloatArray(1)
    private var revBuf2 = FloatArray(1)
    private var revBuf3 = FloatArray(1)
    private var revIdx0 = 0
    private var revIdx1 = 0
    private var revIdx2 = 0
    private var revIdx3 = 0
    private var revLp0 = 0f
    private var revLp1 = 0f
    private var revLp2 = 0f
    private var revLp3 = 0f

    // Real-time RMS envelope follower for Loudness leveling.
    private var rmsSq = 0.01f
    private var currentGain = 1f

    // Effect parameters derived from (preset, strength).
    private var stereoWidth = 1f
    private var haasMix = 0f
    private var reverbWet = 0f
    private var reverbDecay = 0.45f
    private var warmthDrive = 0f
    private var makeupGain = 1f
    private var loudnessAmount = 0f

    fun updateState(state: EffectState) {
        desiredState = state
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount !in 1..2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        channelCount = inputAudioFormat.channelCount
        allocateDelayLines(sampleRate)
        appliedStrength = -1 // force coefficient rebuild for new sample rate
        return inputAudioFormat
    }

    override fun onFlush() {
        resetDelayState()
    }

    override fun onReset() {
        resetDelayState()
        appliedStrength = -1
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val state = desiredState
        val out = replaceOutputBuffer(remaining)
        out.order(ByteOrder.LITTLE_ENDIAN)

        if (state.preset == EffectPreset.Off || state.strength <= 0) {
            out.put(inputBuffer)
            out.flip()
            return
        }

        if (state.preset != appliedPreset || state.strength != appliedStrength) {
            configurePreset(state.preset, state.strength)
        }

        val inOrder = inputBuffer.order()
        inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        processPcm16(inputBuffer, out, remaining)
        inputBuffer.order(inOrder)
        out.flip()
    }

    /** Exposed for unit tests to process raw 16-bit PCM frames directly. */
    internal fun processSamplesForTest(samples: ShortArray, sampleRateHz: Int = 44100, channels: Int = 2): ShortArray {
        sampleRate = sampleRateHz
        channelCount = channels
        allocateDelayLines(sampleRate)
        val state = desiredState
        configurePreset(state.preset, state.strength)
        val inBuf = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) inBuf.putShort(s)
        inBuf.flip()
        val outBuf = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        processPcm16(inBuf, outBuf, samples.size * 2)
        outBuf.flip()
        val result = ShortArray(samples.size)
        for (i in result.indices) result[i] = outBuf.getShort()
        return result
    }

    private fun processPcm16(input: ByteBuffer, output: ByteBuffer, byteCount: Int) {
        val frameBytes = channelCount * 2
        val frames = byteCount / frameBytes
        val scaleIn = 1f / 32768f
        val scaleOut = 32767f
        val filterCount = activeFilterCount
        val useSpatial = haasMix > 0.001f || abs(stereoWidth - 1f) > 0.001f
        val useReverb = reverbWet > 0.001f
        val useWarmth = warmthDrive > 0.001f
        val useLoudness = loudnessAmount > 0.001f
        val gain = makeupGain
        val hLen = haasBuf.size
        val r0Len = revBuf0.size
        val r1Len = revBuf1.size
        val r2Len = revBuf2.size
        val r3Len = revBuf3.size
        val decay = reverbDecay
        val wet = reverbWet
        val dry = 1f - wet * 0.35f

        for (f in 0 until frames) {
            var left: Float
            var right: Float
            if (channelCount == 2) {
                left = input.getShort() * scaleIn
                right = input.getShort() * scaleIn
            } else {
                val m = input.getShort() * scaleIn
                left = m
                right = m
            }

            // 1. Cascaded Biquad EQ filters
            for (i in 0 until filterCount) {
                val bq = filters[i]
                left = bq.processLeft(left)
                if (channelCount == 2) {
                    right = bq.processRight(right)
                } else {
                    right = left
                }
            }

            // 2. Warmth / soft harmonic saturation (HiBass / Vinyl) with unity small-signal gain
            if (useWarmth) {
                val drv = 1f + warmthDrive
                val inv = 1f / drv
                left = tanh((left * drv).toDouble()).toFloat() * inv
                right = if (channelCount == 2) tanh((right * drv).toDouble()).toFloat() * inv else left
            }

            // 3. Mid/Side Stereo Widener + Haas spatial tap (3D Surround / Cinema)
            if (useSpatial && channelCount == 2) {
                val mid = 0.5f * (left + right)
                val side = 0.5f * (left - right) * stereoWidth
                val delayed = haasBuf[haasPos]
                haasBuf[haasPos] = mid
                haasPos++
                if (haasPos >= hLen) haasPos = 0
                left = mid + side + delayed * haasMix
                right = mid - side - delayed * haasMix
            }

            // 4. 4-line FDN Reverb (3D Surround / Cinema)
            if (useReverb) {
                val monoIn = 0.5f * (left + right)
                val d0 = revBuf0[revIdx0]
                val d1 = revBuf1[revIdx1]
                val d2 = revBuf2[revIdx2]
                val d3 = revBuf3[revIdx3]

                // One-pole low-pass damping inside reverb loop for natural room warmth
                revLp0 = d0 * 0.72f + revLp0 * 0.28f
                revLp1 = d1 * 0.72f + revLp1 * 0.28f
                revLp2 = d2 * 0.72f + revLp2 * 0.28f
                revLp3 = d3 * 0.72f + revLp3 * 0.28f

                // Orthogonal Hadamard mixing matrix (factor 0.5)
                val fb = 0.5f * decay
                val m0 = (revLp0 + revLp1 + revLp2 + revLp3) * fb
                val m1 = (revLp0 - revLp1 + revLp2 - revLp3) * fb
                val m2 = (revLp0 + revLp1 - revLp2 - revLp3) * fb
                val m3 = (revLp0 - revLp1 - revLp2 + revLp3) * fb

                revBuf0[revIdx0] = monoIn + m0
                revBuf1[revIdx1] = monoIn + m1
                revBuf2[revIdx2] = monoIn + m2
                revBuf3[revIdx3] = monoIn + m3

                revIdx0++; if (revIdx0 >= r0Len) revIdx0 = 0
                revIdx1++; if (revIdx1 >= r1Len) revIdx1 = 0
                revIdx2++; if (revIdx2 >= r2Len) revIdx2 = 0
                revIdx3++; if (revIdx3 >= r3Len) revIdx3 = 0

                val wetL = (d0 + d2) * 0.5f
                val wetR = (d1 + d3) * 0.5f
                left = left * dry + wetL * wet
                right = right * dry + wetR * wet
            }

            // 5. Real-time RMS Dynamic Range Compressor / Leveler (Loudness)
            if (useLoudness) {
                val energy = 0.5f * (left * left + right * right)
                val alpha = if (energy > rmsSq) 0.004f else 0.0005f
                rmsSq += alpha * (energy - rmsSq)
                val rms = sqrt(rmsSq.coerceAtLeast(1e-6f))
                // Target ~ -13 dBFS (0.22), blend smoothly with loudnessAmount.
                val targetRms = 0.22f
                val desired = if (rms > 0.008f) {
                    (targetRms / rms).coerceIn(0.65f, 1f + 2.4f * loudnessAmount)
                } else {
                    1f
                }
                val blended = 1f + (desired - 1f) * loudnessAmount
                val gAlpha = if (blended < currentGain) 0.012f else 0.0015f
                currentGain += gAlpha * (blended - currentGain)
                left *= currentGain
                right *= currentGain
            }

            // 6. Makeup gain + smooth soft-clip limiter (never harsh digital clip)
            left = softLimit(left * gain)
            if (channelCount == 2) {
                right = softLimit(right * gain)
                output.putShort((left * scaleOut).toInt().coerceIn(-32768, 32767).toShort())
                output.putShort((right * scaleOut).toInt().coerceIn(-32768, 32767).toShort())
            } else {
                output.putShort((left * scaleOut).toInt().coerceIn(-32768, 32767).toShort())
            }
        }
    }

    private fun softLimit(x: Float): Float {
        val ax = abs(x)
        if (ax <= 0.88f) return x
        val excess = (ax - 0.88f) / 0.12f
        val compressed = 0.88f + 0.12f * tanh(excess.toDouble()).toFloat()
        return if (x >= 0f) compressed else -compressed
    }

    private fun configurePreset(preset: EffectPreset, strength: Int) {
        val prevPreset = appliedPreset
        appliedPreset = preset
        appliedStrength = strength
        val level = (strength.coerceIn(0, 100) / 100f)
        val fs = sampleRate.toDouble()

        activeFilterCount = 0
        stereoWidth = 1f
        haasMix = 0f
        reverbWet = 0f
        reverbDecay = 0.45f
        warmthDrive = 0f
        makeupGain = 1f
        loudnessAmount = 0f

        when (preset) {
            EffectPreset.Off -> Unit

            EffectPreset.Vocal -> {
                // HiSound "清澈人声": remove boominess, lift vocal presence & crispness
                filters[0].setHighPass(fs, 110.0, 0.707)
                filters[1].setPeaking(fs, 280.0, 1.0, -4.5 * level)
                filters[2].setPeaking(fs, 2600.0, 1.1, 7.5 * level)
                filters[3].setHighShelf(fs, 5800.0, 0.707, 4.0 * level)
                activeFilterCount = 4
                loudnessAmount = 0.28f * level
                makeupGain = 1f + 0.18f * level
            }

            EffectPreset.Bass -> {
                // HiSound "超重低音" (HiBass): deep low shelf + warm harmonic body
                filters[0].setLowShelf(fs, 85.0, 0.75, 11.5 * level)
                filters[1].setPeaking(fs, 165.0, 1.0, 4.5 * level)
                filters[2].setHighShelf(fs, 5000.0, 0.707, -2.5 * level)
                activeFilterCount = 3
                warmthDrive = 0.45f * level
                makeupGain = 1f - 0.08f * level
            }

            EffectPreset.Surround -> {
                // HiSound "3D 环绕": Mid/Side width + Haas decorrelation + subtle room reflections
                filters[0].setLowShelf(fs, 110.0, 0.707, 3.0 * level)
                filters[1].setHighShelf(fs, 6500.0, 0.707, 3.2 * level)
                activeFilterCount = 2
                stereoWidth = 1f + 1.35f * level
                haasMix = 0.24f * level
                reverbWet = 0.26f * level
                reverbDecay = 0.48f
            }

            EffectPreset.Cinema -> {
                // HiSound "全景影院": punchy lows + clear dialogue + hall FDN reverb
                filters[0].setLowShelf(fs, 90.0, 0.75, 7.5 * level)
                filters[1].setPeaking(fs, 2200.0, 1.2, 4.5 * level)
                filters[2].setHighShelf(fs, 7500.0, 0.707, 2.5 * level)
                activeFilterCount = 3
                stereoWidth = 1f + 0.95f * level
                haasMix = 0.18f * level
                reverbWet = 0.36f * level
                reverbDecay = 0.58f
            }

            EffectPreset.Vinyl -> {
                // HiSound "黑胶助眠": warm mid-lows, silky rolled-off highs, tube/tape saturation
                filters[0].setLowShelf(fs, 150.0, 0.707, 5.0 * level)
                filters[1].setHighShelf(fs, 3200.0, 0.707, -9.0 * level)
                activeFilterCount = 2
                warmthDrive = 0.65f * level
                makeupGain = 1f + 0.06f * level
            }

            EffectPreset.Loudness -> {
                // HiSound "音量均衡": real-time RMS compressor + gentle presence clarity
                filters[0].setHighPass(fs, 75.0, 0.707)
                filters[1].setPeaking(fs, 2400.0, 1.0, 2.5 * level)
                activeFilterCount = 2
                loudnessAmount = 0.95f * level
                makeupGain = 1f + 0.12f * level
            }
        }

        if (prevPreset != preset) {
            for (f in filters) f.resetState()
        }
    }

    private fun allocateDelayLines(fs: Int) {
        haasBuf = FloatArray((fs * 0.011).toInt().coerceAtLeast(16))
        // Mutually prime-ish delay lengths (~23ms, 31ms, 41ms, 53ms) for metallic-free FDN reverb
        revBuf0 = FloatArray((fs * 0.0233).toInt().coerceAtLeast(32))
        revBuf1 = FloatArray((fs * 0.0317).toInt().coerceAtLeast(48))
        revBuf2 = FloatArray((fs * 0.0419).toInt().coerceAtLeast(64))
        revBuf3 = FloatArray((fs * 0.0531).toInt().coerceAtLeast(80))
        resetDelayState()
    }

    private fun resetDelayState() {
        for (f in filters) f.resetState()
        haasBuf.fill(0f)
        haasPos = 0
        revBuf0.fill(0f)
        revBuf1.fill(0f)
        revBuf2.fill(0f)
        revBuf3.fill(0f)
        revIdx0 = 0
        revIdx1 = 0
        revIdx2 = 0
        revIdx3 = 0
        revLp0 = 0f
        revLp1 = 0f
        revLp2 = 0f
        revLp3 = 0f
        rmsSq = 0.01f
        currentGain = 1f
    }

    /** Direct Form II Transposed stereo biquad filter (Robert Bristow-Johnson Audio EQ Cookbook). */
    private class BiquadFilter {
        private var b0 = 1f
        private var b1 = 0f
        private var b2 = 0f
        private var a1 = 0f
        private var a2 = 0f

        private var zl1 = 0f
        private var zl2 = 0f
        private var zr1 = 0f
        private var zr2 = 0f

        fun resetState() {
            zl1 = 0f; zl2 = 0f
            zr1 = 0f; zr2 = 0f
        }

        fun processLeft(x: Float): Float {
            val y = b0 * x + zl1
            zl1 = b1 * x - a1 * y + zl2
            zl2 = b2 * x - a2 * y
            return y
        }

        fun processRight(x: Float): Float {
            val y = b0 * x + zr1
            zr1 = b1 * x - a1 * y + zr2
            zr2 = b2 * x - a2 * y
            return y
        }

        fun setHighPass(fs: Double, freq: Double, q: Double) {
            val w0 = 2.0 * PI * min(freq, fs * 0.45) / fs
            val cosW = cos(w0)
            val alpha = sin(w0) / (2.0 * q)
            setNormalized(
                (1.0 + cosW) * 0.5,
                -(1.0 + cosW),
                (1.0 + cosW) * 0.5,
                1.0 + alpha,
                -2.0 * cosW,
                1.0 - alpha,
            )
        }

        fun setPeaking(fs: Double, freq: Double, q: Double, gainDb: Double) {
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * min(freq, fs * 0.45) / fs
            val cosW = cos(w0)
            val alpha = sin(w0) / (2.0 * q)
            setNormalized(
                1.0 + alpha * a,
                -2.0 * cosW,
                1.0 - alpha * a,
                1.0 + alpha / a,
                -2.0 * cosW,
                1.0 - alpha / a,
            )
        }

        fun setLowShelf(fs: Double, freq: Double, q: Double, gainDb: Double) {
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * min(freq, fs * 0.45) / fs
            val cosW = cos(w0)
            val alpha = sin(w0) / (2.0 * q)
            val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
            setNormalized(
                a * ((a + 1.0) - (a - 1.0) * cosW + twoSqrtAAlpha),
                2.0 * a * ((a - 1.0) - (a + 1.0) * cosW),
                a * ((a + 1.0) - (a - 1.0) * cosW - twoSqrtAAlpha),
                (a + 1.0) + (a - 1.0) * cosW + twoSqrtAAlpha,
                -2.0 * ((a - 1.0) + (a + 1.0) * cosW),
                (a + 1.0) + (a - 1.0) * cosW - twoSqrtAAlpha,
            )
        }

        fun setHighShelf(fs: Double, freq: Double, q: Double, gainDb: Double) {
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * min(freq, fs * 0.45) / fs
            val cosW = cos(w0)
            val alpha = sin(w0) / (2.0 * q)
            val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
            setNormalized(
                a * ((a + 1.0) + (a - 1.0) * cosW + twoSqrtAAlpha),
                -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW),
                a * ((a + 1.0) + (a - 1.0) * cosW - twoSqrtAAlpha),
                (a + 1.0) - (a - 1.0) * cosW + twoSqrtAAlpha,
                2.0 * ((a - 1.0) - (a + 1.0) * cosW),
                (a + 1.0) - (a - 1.0) * cosW - twoSqrtAAlpha,
            )
        }

        private fun setNormalized(nb0: Double, nb1: Double, nb2: Double, na0: Double, na1: Double, na2: Double) {
            val inv = 1.0 / max(abs(na0), 1e-12)
            b0 = (nb0 * inv).toFloat()
            b1 = (nb1 * inv).toFloat()
            b2 = (nb2 * inv).toFloat()
            a1 = (na1 * inv).toFloat()
            a2 = (na2 * inv).toFloat()
        }
    }
}
