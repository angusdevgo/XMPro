package teikengstudio.xmpro.player

import android.content.Context
import android.os.PowerManager
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Hosts the single ExoPlayer instance for the process so playback keeps running
 * in the background and keeps a MediaSession for notifications and lockscreen.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var player: ExoPlayer? = null
    private var session: MediaSession? = null

    private val effects = AudioEffects()
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var audioSessionId = 0

    /**
     * Kept held across the gap between one episode ending and the next stream
     * starting to play so Doze / aggressive ROMs do not freeze the resolve call
     * while the screen is locked.
     */
    private var transitionWakeLock: PowerManager.WakeLock? = null
    private var transitionTimeout: Job? = null
    private var transitioning = false

    private val callback = object : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult =
            MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(
                    MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS,
                )
                .setAvailablePlayerCommands(
                    MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                        .add(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
                        .add(Player.COMMAND_SEEK_TO_NEXT)
                        .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                        .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                        .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                        .build(),
                )
                .build()
    }

    /**
     * Exposes standard next/previous commands on the single-item ExoPlayer.
     *
     * Media3 builds the system media card and ColorOS Fluid Cloud from native
     * Player commands; advertising both directions here avoids relying on custom
     * layout buttons that collide with system transport slots.
     */
    private inner class QueueForwardingPlayer(delegate: ExoPlayer) : ForwardingPlayer(delegate) {
        override fun getAvailableCommands(): Player.Commands {
            val base = super.getAvailableCommands()
            if (mediaItemCount == 0) return base
            return base.buildUpon()
                .add(COMMAND_SEEK_TO_PREVIOUS)
                .add(COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                .add(COMMAND_SEEK_TO_NEXT)
                .add(COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                .build()
        }

        override fun isCommandAvailable(command: Int): Boolean {
            if (mediaItemCount > 0 && command in QUEUE_COMMANDS) return true
            return super.isCommandAvailable(command)
        }

        override fun hasNextMediaItem(): Boolean =
            mediaItemCount > 0 && PlaybackQueueBridge.queue.value.hasNext

        // The first episode has nowhere to go, and stepping back there restarts
        // it, so the button stays available instead of vanishing.
        override fun hasPreviousMediaItem(): Boolean = mediaItemCount > 0

        override fun seekToNext() {
            beginTransition()
            PlaybackQueueBridge.request(PlaybackQueueBridge.Command.Next)
        }

        override fun seekToNextMediaItem() {
            beginTransition()
            PlaybackQueueBridge.request(PlaybackQueueBridge.Command.Next)
        }

        override fun seekToPrevious() {
            beginTransition()
            PlaybackQueueBridge.request(PlaybackQueueBridge.Command.Previous)
        }

        override fun seekToPreviousMediaItem() {
            beginTransition()
            PlaybackQueueBridge.request(PlaybackQueueBridge.Command.Previous)
        }
    }

    private fun beginTransition() {
        transitioning = true
        val lock = transitionWakeLock ?: run {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "xmpro:track_transition")
                ?.apply { setReferenceCounted(false) }
                ?.also { transitionWakeLock = it }
        }
        runCatching { lock?.acquire(TRANSITION_TIMEOUT_MS) }
        transitionTimeout?.cancel()
        transitionTimeout = serviceScope.launch {
            delay(TRANSITION_TIMEOUT_MS)
            endTransition()
        }
    }

    private fun endTransition() {
        transitioning = false
        transitionTimeout?.cancel()
        transitionTimeout = null
        runCatching {
            if (transitionWakeLock?.isHeld == true) transitionWakeLock?.release()
        }
    }

    override fun onCreate() {
        super.onCreate()
        val exo = ExoPlayer.Builder(this)
            .setRenderersFactory(SmartSkip.renderersFactory(this))
            .build()
            .apply {
                // Without a declared focus request the app played over every
                // other sound and never took part in the system's focus rules:
                // a call or a voice message left the stream in an undefined
                // state instead of pausing and resuming it.
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                        .build(),
                    /* handleAudioFocus = */ true,
                )
                // Long listens happen with the screen off; without this the
                // network radio is allowed to sleep mid-episode and the stream
                // simply stops where the buffer ran out.
                setWakeMode(C.WAKE_MODE_NETWORK)
                setHandleAudioBecomingNoisy(true)
            }
        exo.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_ENDED -> {
                        if (PlaybackQueueBridge.queue.value.hasNext) {
                            beginTransition()
                        }
                        PlaybackQueueBridge.notifyEnded(exo.currentMediaItem?.mediaId)
                    }

                    // The gap between two episodes is over once an item is
                    // ready, whether it is the new stream or the paused one.
                    Player.STATE_READY -> endTransition()

                    Player.STATE_IDLE -> endTransition()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                endTransition()
            }
        })
        // The session id only exists once an audio renderer is attached, and it
        // changes when the output device does; both cases re-apply the preset.
        exo.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioSessionIdChanged(eventTime: AnalyticsListener.EventTime, audioSessionId: Int) {
                this@PlaybackService.audioSessionId = audioSessionId
                effects.apply(audioSessionId, EffectBus.state.value)
            }
        })
        serviceScope.launch {
            EffectBus.state.collect { state -> effects.apply(audioSessionId, state) }
        }
        player = exo
        session = MediaSession.Builder(this, QueueForwardingPlayer(exo))
            .setCallback(callback)
            // The default loader already fetches https artwork, which is what the
            // notification and lock screen need.
            .build()
    }

    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        // Keep the service in foreground while resolving the next episode so
        // lockscreen battery/network policies do not freeze the transition.
        super.onUpdateNotification(session, startInForegroundRequired || transitioning)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        val exo = player ?: return
        if (!exo.playWhenReady || exo.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        endTransition()
        serviceScope.cancel()
        effects.release()
        session?.run {
            player.clearMediaItems()
            release()
        }
        session = null
        player?.release()
        player = null
        super.onDestroy()
    }

    private companion object {
        const val TRANSITION_TIMEOUT_MS = 30_000L
        val QUEUE_COMMANDS = setOf(
            Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
            Player.COMMAND_SEEK_TO_NEXT,
            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
        )
    }
}

/**
 * Builds the playing item, including the metadata the notification and lock
 * screen display. Without it only the stream URL was known and both surfaces
 * showed an empty title.
 */
internal fun mediaItemFor(
    url: String,
    mediaId: String,
    title: String,
    artist: String,
    artworkUrl: String?,
    durationMs: Long = 0L,
): MediaItem = MediaItem.Builder()
    .setMediaId(mediaId)
    .setUri(url)
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist.ifBlank { null })
            // The catalogue length is known before playback starts; without it
            // the media card has no total to show until the player is prepared,
            // and on some launchers no time at all.
            .setDurationMs(durationMs.takeIf { it > 0 })
            .setArtworkUri(
                artworkUrl
                    ?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
                    ?.let { android.net.Uri.parse(it) },
            )
            .build(),
    )
    .build()
