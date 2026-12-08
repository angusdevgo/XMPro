package teikengstudio.xmpro.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Sound presets offered in the player settings.
 *
 * The ids are persisted, so they must stay stable; the labels are what the user
 * reads and can change freely.
 */
enum class EffectPreset(val id: String, val label: String) {
    Off("off", "关闭"),
    Vocal("vocal", "清澈人声"),
    Bass("bass", "超重低音"),
    Surround("surround", "3D 环绕"),
    Cinema("cinema", "全景影院"),
    Vinyl("vinyl", "黑胶助眠"),
    Loudness("loudness", "音量均衡"),
    ;

    companion object {
        fun of(id: String?): EffectPreset = entries.firstOrNull { it.id == id } ?: Off
    }
}

/** One effect setting pair, shared between the settings screen and the service. */
data class EffectState(val preset: EffectPreset = EffectPreset.Off, val strength: Int = 50)

/**
 * Settings bridge between the UI and the software DSP processor in [PlaybackService].
 */
object EffectBus {
    private val _state = MutableStateFlow(EffectState())
    val state: StateFlow<EffectState> = _state.asStateFlow()

    /** Shared PCM DSP processor wired into Media3's AudioSink. */
    val dsp: HiSoundAudioProcessor = HiSoundAudioProcessor()

    fun publish(preset: EffectPreset, strength: Int) {
        val next = EffectState(preset, strength.coerceIn(0, 100))
        _state.value = next
        dsp.updateState(next)
    }
}

/**
 * Applies [EffectState] to the software DSP processor.
 *
 * Kept as a lightweight facade for [PlaybackService] compatibility; all actual
 * filtering now happens in [HiSoundAudioProcessor] so effects work reliably on
 * every Android device regardless of vendor audio HAL policies.
 */
class AudioEffects {
    fun apply(@Suppress("UNUSED_PARAMETER") sessionId: Int, state: EffectState) {
        EffectBus.dsp.updateState(state)
    }

    fun release() {
        EffectBus.dsp.updateState(EffectState(EffectPreset.Off, 0))
    }
}
