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
import teikengstudio.xmpro.nativebridge.XmproNative

/**
 * Lightweight software PCM DSP processor for curated listening presets:
 * multi-band biquad EQ, adaptive noise gate, RMS dynamic leveler,
 * Mid/Side + Haas spatializer with 4-line FDN room reverb, warm saturation,
 * and adaptive peak/soft-clip limiter for extra volume boost.
 */
class HiSoundAudioProcessor : BaseAudioProcessor() {

    @Volatile
    private var desiredState: EffectState = EffectState()

    @Volatile
    private var bypassVolumeBoost: Boolean = false

    private var appliedPreset: EffectPreset = EffectPreset.Off
    private var appliedStrength: Int = -1
    private var appliedVolumeBoost: Int = -1
    private var sampleRate: Int = 44100
    private var channelCount: Int = 2

    // Native Rust DSP handle (0 when running in Kotlin fallback mode).
    private var nativeHandle: Long = 0L

    private fun ensureNativeHandle(): Long {
        if (!XmproNative.isAvailable) return 0L
        if (nativeHandle == 0L) {
            nativeHandle = XmproNative.dspCreate()
            if (nativeHandle != 0L) {
                XmproNative.dspSetFormat(nativeHandle, sampleRate, channelCount)
            }
        }
        return nativeHandle
    }

    private fun presetId(preset: EffectPreset): Int = when (preset) {
        EffectPreset.Off -> 0
        EffectPreset.Vocal -> 1
        EffectPreset.Denoise -> 2
        EffectPreset.Loudness -> 3
        EffectPreset.FastPace -> 4
        EffectPreset.Sleep -> 5
        EffectPreset.Surround -> 6
        EffectPreset.Bass -> 7
    }

    // Up to 4 cascaded biquad filters per channel (L=0, R=1).
    private val filters = Array(4) { BiquadFilter() }
    private var activeFilterCount = 0

    // Stereo Haas / decorrelation short delay (~11ms).
    private var haasBuf = FloatArray(1)
    private var haasPos = 0

    // 4-line Feedback Delay Network (FDN) reverb with adjustable active length (room vs valley).
    private var revBuf0 = FloatArray(1)
    private var revBuf1 = FloatArray(1)
    private var revBuf2 = FloatArray(1)
    private var revBuf3 = FloatArray(1)
    private var revLen0 = 1
    private var revLen1 = 1
    private var revLen2 = 1
    private var revLen3 = 1
    private var revIdx0 = 0
    private var revIdx1 = 0
    private var revIdx2 = 0
    private var revIdx3 = 0
    private var revLp0 = 0f
    private var revLp1 = 0f
    private var revLp2 = 0f
    private var revLp3 = 0f

    // Real-time RMS envelope follower (Loudness), fast noise-gate envelope (Denoise),
    // and peak limiter envelope for extra volume boost (+1..+10).
    private var rmsSq = 0.01f
    private var currentGain = 1f
    private var gateEnv = 0.05f
    private var gateGain = 1f
    private var boostPeakEnv = 0.85f
    private var boostGain = 1f

    // Preset DSP parameters.
    private var stereoWidth = 1f
    private var haasMix = 0f
    private var reverbWet = 0f
    private var reverbDecay = 0.45f
    private var reverbDamp = 0.28f
    private var reverbScale = 0.55f
    private var warmthDrive = 0f
    private var makeupGain = 1f
    private var loudnessAmount = 0f
    private var denoiseAmount = 0f

    fun updateState(state: EffectState) {
        desiredState = state
    }

    fun setBypassVolumeBoost(bypass: Boolean) {
        bypassVolumeBoost = bypass
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount !in 1..2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        channelCount = inputAudioFormat.channelCount
        val h = ensureNativeHandle()
        if (h != 0L) {
            XmproNative.dspSetFormat(h, sampleRate, channelCount)
        } else {
            allocateDelayLines(sampleRate)
        }
        appliedStrength = -1
        return inputAudioFormat
    }

    override fun onFlush() {
        if (nativeHandle != 0L) {
            XmproNative.dspReset(nativeHandle)
        } else {
            resetDelayState()
        }
    }

    override fun onReset() {
        if (nativeHandle != 0L) {
            XmproNative.dspDestroy(nativeHandle)
            nativeHandle = 0L
        } else {
            resetDelayState()
        }
        appliedStrength = -1
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val state = desiredState
        val out = replaceOutputBuffer(remaining)
        out.order(ByteOrder.LITTLE_ENDIAN)

        val effectActive = state.preset != EffectPreset.Off && state.strength > 0
        val boostLevel = if (bypassVolumeBoost && !effectActive) 0 else state.volumeBoost.coerceIn(0, MAX_VOLUME_BOOST)
        if (!effectActive && boostLevel <= 0) {
            out.put(inputBuffer)
            out.flip()
            return
        }

        val effectivePreset = if (effectActive) state.preset else EffectPreset.Off
        val effectiveStrength = if (effectActive) state.strength else 0
        val handle = ensureNativeHandle()
        if (handle != 0L) {
            if (effectivePreset != appliedPreset || effectiveStrength != appliedStrength || boostLevel != appliedVolumeBoost) {
                appliedPreset = effectivePreset
                appliedStrength = effectiveStrength
                appliedVolumeBoost = boostLevel
                XmproNative.dspConfigure(handle, presetId(effectivePreset), effectiveStrength, boostLevel)
            }
            if (inputBuffer.isDirect && out.isDirect) {
                val written = XmproNative.dspProcessDirect(
                    handle,
                    inputBuffer,
                    inputBuffer.position(),
                    out,
                    out.position(),
                    remaining,
                )
                if (written > 0) {
                    inputBuffer.position(inputBuffer.position() + written)
                    out.position(out.position() + written)
                    out.flip()
                    return
                }
            } else {
                val inArr = ByteArray(remaining)
                inputBuffer.get(inArr)
                val outArr = ByteArray(remaining)
                val written = XmproNative.dspProcessArray(handle, inArr, outArr, remaining)
                if (written > 0) {
                    out.put(outArr, 0, written)
                    out.flip()
                    return
                }
            }
        }

        if (effectivePreset != appliedPreset || effectiveStrength != appliedStrength || boostLevel != appliedVolumeBoost) {
            configurePreset(effectivePreset, effectiveStrength, boostLevel)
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
        val effectActive = state.preset != EffectPreset.Off && state.strength > 0
        val boostLevel = if (bypassVolumeBoost && !effectActive) 0 else state.volumeBoost.coerceIn(0, MAX_VOLUME_BOOST)
        if (!effectActive && boostLevel <= 0) {
            return samples.copyOf()
        }
        configurePreset(
            if (effectActive) state.preset else EffectPreset.Off,
            if (effectActive) state.strength else 0,
            boostLevel,
        )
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
        val useDenoise = denoiseAmount > 0.001f
        val useSpatial = haasMix > 0.001f || abs(stereoWidth - 1f) > 0.001f
        val useReverb = reverbWet > 0.001f
        val useWarmth = warmthDrive > 0.001f
        val useLoudness = loudnessAmount > 0.001f
        val gain = makeupGain * boostGain
        val useBoostLimiter = boostGain > 1.001f
        val hLen = haasBuf.size
        val r0Len = revLen0
        val r1Len = revLen1
        val r2Len = revLen2
        val r3Len = revLen3
        val decay = reverbDecay
        val dampKeep = 1f - reverbDamp
        val dampPrev = reverbDamp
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

            // 1. Adaptive soft noise gate (智能降噪)
            if (useDenoise) {
                val peak = max(abs(left), abs(right))
                val eAlpha = if (peak > gateEnv) 0.04f else 0.0012f
                gateEnv += eAlpha * (peak - gateEnv)
                val threshold = 0.014f + 0.016f * denoiseAmount
                val target = if (gateEnv >= threshold) {
                    1f
                } else {
                    val ratio = (gateEnv / threshold).coerceIn(0f, 1f)
                    val floor = 1f - 0.85f * denoiseAmount
                    floor + (1f - floor) * ratio * ratio
                }
                val gAlpha = if (target > gateGain) 0.025f else 0.003f
                gateGain += gAlpha * (target - gateGain)
                left *= gateGain
                right *= gateGain
            }

            // 2. Cascaded Biquad EQ filters
            for (i in 0 until filterCount) {
                val bq = filters[i]
                left = bq.processLeft(left)
                right = if (channelCount == 2) bq.processRight(right) else left
            }

            // 3. Warmth / soft harmonic saturation (Bass) with unity small-signal gain
            if (useWarmth) {
                val drv = 1f + warmthDrive
                val inv = 1f / drv
                left = tanh((left * drv).toDouble()).toFloat() * inv
                right = if (channelCount == 2) tanh((right * drv).toDouble()).toFloat() * inv else left
            }

            // 5. Mid/Side Stereo Widener or Vocal Isolation + Haas spatial tap
            if (useSpatial && channelCount == 2) {
                val mid = 0.5f * (left + right)
                val side = 0.5f * (left - right) * stereoWidth
                if (haasMix > 0.001f) {
                    val delayed = haasBuf[haasPos]
                    haasBuf[haasPos] = mid
                    haasPos++
                    if (haasPos >= hLen) haasPos = 0
                    left = mid + side + delayed * haasMix
                    right = mid - side - delayed * haasMix
                } else {
                    left = mid + side
                    right = mid - side
                }
            }

            // 6. Tunable 4-line FDN Reverb (Theater / Valley / Live / Suspense / Gallery)
            if (useReverb) {
                val monoIn = 0.5f * (left + right)
                val d0 = revBuf0[revIdx0]
                val d1 = revBuf1[revIdx1]
                val d2 = revBuf2[revIdx2]
                val d3 = revBuf3[revIdx3]

                revLp0 = d0 * dampKeep + revLp0 * dampPrev
                revLp1 = d1 * dampKeep + revLp1 * dampPrev
                revLp2 = d2 * dampKeep + revLp2 * dampPrev
                revLp3 = d3 * dampKeep + revLp3 * dampPrev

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

            // 7. Real-time RMS Dynamic Range Compressor / Leveler (音量均衡)
            if (useLoudness) {
                val energy = 0.5f * (left * left + right * right)
                val alpha = if (energy > rmsSq) 0.004f else 0.0005f
                rmsSq += alpha * (energy - rmsSq)
                val rms = sqrt(rmsSq.coerceAtLeast(1e-6f))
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

            // 7. Makeup gain + volume boost adaptive peak limiter + smooth soft-clip limiter
            var outL = left * gain
            var outR = right * gain
            if (useBoostLimiter) {
                val peak = max(abs(outL), abs(outR))
                val envAlpha = if (peak > boostPeakEnv) 0.35f else 0.0025f
                boostPeakEnv += envAlpha * (peak - boostPeakEnv)
                if (boostPeakEnv > 0.86f) {
                    val limitGain = (0.86f + 0.08f * tanh(((boostPeakEnv - 0.86f) * 2.5f).toDouble()).toFloat()) / boostPeakEnv
                    outL *= limitGain
                    outR *= limitGain
                }
            }
            left = softLimit(outL)
            if (channelCount == 2) {
                right = softLimit(outR)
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

    private fun configurePreset(preset: EffectPreset, strength: Int, volumeBoost: Int = 0) {
        val prevPreset = appliedPreset
        appliedPreset = preset
        appliedStrength = strength
        appliedVolumeBoost = volumeBoost.coerceIn(0, MAX_VOLUME_BOOST)
        // +1.4 dB per step (up to +14 dB / ~5.0x linear gain at +10).
        boostGain = if (appliedVolumeBoost > 0) {
            10.0.pow((appliedVolumeBoost * 1.4) / 20.0).toFloat()
        } else {
            1f
        }
        val level = (strength.coerceIn(0, 100) / 100f)
        val fs = sampleRate.toDouble()

        activeFilterCount = 0
        stereoWidth = 1f
        haasMix = 0f
        reverbWet = 0f
        reverbDecay = 0.45f
        reverbDamp = 0.28f
        reverbScale = 0.55f
        warmthDrive = 0f
        makeupGain = 1f
        loudnessAmount = 0f
        denoiseAmount = 0f

        when (preset) {
            EffectPreset.Off -> Unit

            EffectPreset.Vocal -> {
                // 清澈人声: remove boominess, lift vocal presence & articulation
                filters[0].setHighPass(fs, 110.0, 0.707)
                filters[1].setPeaking(fs, 280.0, 1.0, -4.5 * level)
                filters[2].setPeaking(fs, 2600.0, 1.1, 7.5 * level)
                filters[3].setHighShelf(fs, 5800.0, 0.707, 4.0 * level)
                activeFilterCount = 4
                loudnessAmount = 0.28f * level
                makeupGain = 1f + 0.18f * level
            }

            EffectPreset.Denoise -> {
                // 智能降噪: rumble HPF + hiss LPF + adaptive soft noise gate
                filters[0].setHighPass(fs, 95.0, 0.707)
                filters[1].setPeaking(fs, 2400.0, 1.0, 2.5 * level)
                filters[2].setLowPass(fs, 9500.0 - 2500.0 * level, 0.707)
                activeFilterCount = 3
                denoiseAmount = 0.95f * level
            }

            EffectPreset.Loudness -> {
                // 音量均衡: real-time RMS compressor + gentle presence clarity
                filters[0].setHighPass(fs, 75.0, 0.707)
                filters[1].setPeaking(fs, 2400.0, 1.0, 2.5 * level)
                activeFilterCount = 2
                loudnessAmount = 0.95f * level
                makeupGain = 1f + 0.12f * level
            }

            EffectPreset.FastPace -> {
                // 快节奏: silence skipping via SmartSkip + crisp voice focus
                filters[0].setHighPass(fs, 100.0, 0.707)
                filters[1].setPeaking(fs, 2500.0, 1.1, 4.0 * level)
                activeFilterCount = 2
                makeupGain = 1f + 0.08f * level
            }

            EffectPreset.Sleep -> {
                // 柔和助眠: soft warm low-mids, rolled-off sharp highs, gentle leveling
                filters[0].setLowShelf(fs, 160.0, 0.707, 4.0 * level)
                filters[1].setPeaking(fs, 2800.0, 0.9, -3.5 * level)
                filters[2].setHighShelf(fs, 4200.0, 0.707, -8.5 * level)
                activeFilterCount = 3
                loudnessAmount = 0.45f * level
                makeupGain = 1f - 0.06f * level
            }

            EffectPreset.Surround -> {
                // 环绕声场: Mid/Side width + Haas decorrelation + subtle room
                filters[0].setLowShelf(fs, 110.0, 0.707, 3.0 * level)
                filters[1].setHighShelf(fs, 6500.0, 0.707, 3.2 * level)
                activeFilterCount = 2
                stereoWidth = 1f + 1.35f * level
                haasMix = 0.25f * level
                reverbScale = 0.52f
                reverbWet = 0.26f * level
                reverbDecay = 0.48f
                reverbDamp = 0.26f
            }

            EffectPreset.Bass -> {
                // 低音增强: deep low shelf + warm harmonic body
                filters[0].setLowShelf(fs, 85.0, 0.75, 11.5 * level)
                filters[1].setPeaking(fs, 165.0, 1.0, 4.5 * level)
                filters[2].setHighShelf(fs, 5000.0, 0.707, -2.5 * level)
                activeFilterCount = 3
                warmthDrive = 0.45f * level
                makeupGain = 1f - 0.08f * level
            }
        }

        updateReverbLengths()
        if (prevPreset != preset) {
            for (f in filters) f.resetState()
        }
    }

    private fun updateReverbLengths() {
        val s = reverbScale.coerceIn(0.25f, 1.0f)
        revLen0 = (revBuf0.size * s).toInt().coerceIn(32, revBuf0.size)
        revLen1 = (revBuf1.size * s).toInt().coerceIn(48, revBuf1.size)
        revLen2 = (revBuf2.size * s).toInt().coerceIn(64, revBuf2.size)
        revLen3 = (revBuf3.size * s).toInt().coerceIn(80, revBuf3.size)
        if (revIdx0 >= revLen0) revIdx0 = 0
        if (revIdx1 >= revLen1) revIdx1 = 0
        if (revIdx2 >= revLen2) revIdx2 = 0
        if (revIdx3 >= revLen3) revIdx3 = 0
    }

    private fun allocateDelayLines(fs: Int) {
        haasBuf = FloatArray((fs * 0.011).toInt().coerceAtLeast(16))
        // Max FDN delay lengths up to ~48ms..107ms (supports spacious Valley reverb cleanly)
        revBuf0 = FloatArray((fs * 0.0487).toInt().coerceAtLeast(64))
        revBuf1 = FloatArray((fs * 0.0641).toInt().coerceAtLeast(80))
        revBuf2 = FloatArray((fs * 0.0829).toInt().coerceAtLeast(96))
        revBuf3 = FloatArray((fs * 0.1069).toInt().coerceAtLeast(120))
        updateReverbLengths()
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
        gateEnv = 0.05f
        gateGain = 1f
        boostPeakEnv = 0.85f
    }

    /** Direct Form II Transposed stereo biquad filter (Audio EQ Cookbook). */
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

        fun setLowPass(fs: Double, freq: Double, q: Double) {
            val w0 = 2.0 * PI * min(freq, fs * 0.45) / fs
            val cosW = cos(w0)
            val alpha = sin(w0) / (2.0 * q)
            setNormalized(
                (1.0 - cosW) * 0.5,
                1.0 - cosW,
                (1.0 - cosW) * 0.5,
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
