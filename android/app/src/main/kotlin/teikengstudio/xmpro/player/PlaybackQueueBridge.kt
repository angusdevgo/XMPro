package teikengstudio.xmpro.player

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import teikengstudio.xmpro.model.Track

/**
 * Connects the media session with the app's play queue.
 *
 * The service owns a player with a single media item because every episode has
 * to be resolved (and, for paid tracks, debited) through the client before it
 * can play. That leaves the notification and Bluetooth without a queue to walk,
 * so their next/previous buttons are routed back to the view model through this
 * in-process bridge instead of touching the player directly.
 */
object PlaybackQueueBridge {

    enum class Command { Next, Previous }

    data class Snapshot(
        val index: Int,
        val size: Int,
        val tracks: List<Track> = emptyList(),
        val playingId: String? = null,
    ) {
        val hasPrevious: Boolean get() = index > 0
        val hasNext: Boolean get() = index in 0 until size - 1
    }

    private val _commands = MutableSharedFlow<Command>(extraBufferCapacity = 8)
    val commands: SharedFlow<Command> = _commands.asSharedFlow()

    /**
     * In-process track-end signal emitted directly by [PlaybackService].
     *
     * Going straight from the foreground service avoids waiting on Binder IPC
     * through MediaController when the screen is off.
     */
    private val _ended = MutableSharedFlow<String?>(extraBufferCapacity = 4)
    val ended: SharedFlow<String?> = _ended.asSharedFlow()

    /** Signals the service to release transition locks when advancing stops or fails. */
    private val _transitionFinished = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val transitionFinished: SharedFlow<Unit> = _transitionFinished.asSharedFlow()

    private val _queue = MutableStateFlow(Snapshot(index = 0, size = 0))
    val queue: StateFlow<Snapshot> = _queue.asStateFlow()

    fun hasCommandCollector(): Boolean = _commands.subscriptionCount.value > 0

    fun hasEndedCollector(): Boolean = _ended.subscriptionCount.value > 0

    fun publish(snapshot: Snapshot) {
        _queue.value = snapshot
    }

    fun request(command: Command) {
        _commands.tryEmit(command)
    }

    fun notifyEnded(mediaId: String?) {
        _ended.tryEmit(mediaId)
    }

    fun notifyTransitionFinished() {
        _transitionFinished.tryEmit(Unit)
    }
}
