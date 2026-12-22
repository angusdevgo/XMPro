package teikengstudio.xmpro.player

import android.media.audiofx.LoudnessEnhancer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Curated audiobook & audio sound presets.
 *
 * Legacy preset ids removed during streamlining map cleanly to their closest
 * surviving preset via [LEGACY_ALIASES] so persisted `state.json` stays valid.
 */
enum class EffectPreset(val id: String, val label: String, val subtitle: String) {
    Off("off", "原声", "关闭音效，硬件直出更省电"),
    Vocal("vocal", "清澈人声", "突出人声清晰度与中高频"),
    Denoise("denoise", "智能降噪", "压低底噪与环境嘶声"),
    Loudness("loudness", "音量均衡", "平衡播讲声音忽大忽小"),
    FastPace("fast_pace", "快节奏", "自动缩短句间静音停顿"),
    Sleep("sleep", "柔和助眠", "削减刺耳高频，适合睡前"),
    Surround("surround", "环绕声场", "拓宽多人剧的空间纵深感"),
    Bass("bass", "低音增强", "增强低频厚度与弹性下潜"),
    ;

    companion object {
        private val LEGACY_ALIASES: Map<String, EffectPreset> = mapOf(
            "pure_vocal" to Vocal,
            "library" to Vocal,
            "restore" to Vocal,
            "cinema" to Surround,
            "valley" to Surround,
            "live" to Surround,
            "gallery" to Surround,
            "vinyl" to Sleep,
            "tape" to Sleep,
            "cafe" to Sleep,
            "lyrical" to Sleep,
            "alpha_wave" to Sleep,
            "suspense" to Bass,
        )

        fun of(id: String?): EffectPreset {
            if (id.isNullOrEmpty()) return Off
            return entries.firstOrNull { it.id == id } ?: LEGACY_ALIASES[id] ?: Off
        }
    }
}

/** Maximum extra volume boost steps above system max volume (0 = off, 1..10 = +1..+10). */
const val MAX_VOLUME_BOOST = 10

/** One effect + volume boost setting tuple, shared between the UI and the service. */
data class EffectState(
    val preset: EffectPreset = EffectPreset.Off,
    val strength: Int = 50,
    val volumeBoost: Int = 0,
)

/**
 * Settings bridge between the UI and the software DSP processor in [PlaybackService].
 */
object EffectBus {
    private val _state = MutableStateFlow(EffectState())
    val state: StateFlow<EffectState> = _state.asStateFlow()

    /** Shared PCM DSP processor wired into Media3's AudioSink. */
    val dsp: HiSoundAudioProcessor = HiSoundAudioProcessor()

    fun publish(
        preset: EffectPreset,
        strength: Int,
        volumeBoost: Int = _state.value.volumeBoost,
    ) {
        val next = EffectState(
            preset = preset,
            strength = strength.coerceIn(0, 100),
            volumeBoost = volumeBoost.coerceIn(0, MAX_VOLUME_BOOST),
        )
        _state.value = next
        dsp.updateState(next)
        SmartSkip.setForceSilenceSkip(preset == EffectPreset.FastPace && next.strength > 0)
    }

    fun publishVolumeBoost(volumeBoost: Int) {
        val cur = _state.value
        publish(cur.preset, cur.strength, volumeBoost)
    }
}

/**
 * Applies [EffectState] to the audio pipeline.
 *
 * When no preset is active and only [EffectState.volumeBoost] is enabled, tries
 * Android's native [LoudnessEnhancer] first so pure volume boost does not force
 * software floating-point PCM processing or disable hardware DSP offload; falls
 * back seamlessly to [HiSoundAudioProcessor] if the device rejects it.
 */
class AudioEffects {
    private var enhancer: LoudnessEnhancer? = null
    private var enhancerSessionId: Int = 0

    @Volatile
    var hardwareBoostActive: Boolean = false
        private set

    fun apply(sessionId: Int, state: EffectState) {
        val pureBoost = (state.preset == EffectPreset.Off || state.strength <= 0) && state.volumeBoost > 0
        var handledByHardware = false
        if (pureBoost && sessionId > 0) {
            handledByHardware = applyHardwareBoost(sessionId, state.volumeBoost)
        } else {
            releaseEnhancer()
        }
        hardwareBoostActive = handledByHardware
        EffectBus.dsp.setBypassVolumeBoost(handledByHardware)
        EffectBus.dsp.updateState(state)
        SmartSkip.setForceSilenceSkip(state.preset == EffectPreset.FastPace && state.strength > 0)
    }

    private fun applyHardwareBoost(sessionId: Int, boostStep: Int): Boolean {
        return try {
            if (enhancer == null || enhancerSessionId != sessionId) {
                releaseEnhancer()
                enhancer = LoudnessEnhancer(sessionId)
                enhancerSessionId = sessionId
            }
            val gainMb = boostStep.coerceIn(1, MAX_VOLUME_BOOST) * BOOST_STEP_MB
            enhancer?.setTargetGain(gainMb)
            enhancer?.enabled = true
            true
        } catch (error: Throwable) {
            Log.w("XMProPower", "LoudnessEnhancer unavailable, falling back to software boost: ${error.message}")
            releaseEnhancer()
            false
        }
    }

    private fun releaseEnhancer() {
        runCatching { enhancer?.enabled = false }
        runCatching { enhancer?.release() }
        enhancer = null
        enhancerSessionId = 0
    }

    fun release() {
        releaseEnhancer()
        hardwareBoostActive = false
        EffectBus.dsp.setBypassVolumeBoost(false)
        EffectBus.dsp.updateState(EffectState(EffectPreset.Off, 0, 0))
        SmartSkip.setForceSilenceSkip(false)
    }

    private companion object {
        /** +1.2 dB per step (10 steps = +12 dB max). */
        const val BOOST_STEP_MB = 120
    }
}
