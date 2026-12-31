package teikengstudio.xmpro.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import teikengstudio.xmpro.api.AlbumSkipSegment
import teikengstudio.xmpro.api.XmlyExperience
import teikengstudio.xmpro.api.XmlyHistory
import teikengstudio.xmpro.api.XmlyLogin
import teikengstudio.xmpro.data.AccountSummary
import teikengstudio.xmpro.data.AppContainer
import teikengstudio.xmpro.model.Album
import teikengstudio.xmpro.model.AlbumPage
import teikengstudio.xmpro.model.FavoritePage
import teikengstudio.xmpro.model.HistoryRecord
import teikengstudio.xmpro.model.HomeAlbumStats
import teikengstudio.xmpro.model.HomeCategoryGroup
import teikengstudio.xmpro.model.HomeChannel
import teikengstudio.xmpro.model.HomeSection
import teikengstudio.xmpro.model.HomeTab
import teikengstudio.xmpro.model.SearchPage
import teikengstudio.xmpro.model.SubscriptionItem
import teikengstudio.xmpro.model.SubscriptionPage
import teikengstudio.xmpro.model.Track
import teikengstudio.xmpro.model.UpdateItem
import teikengstudio.xmpro.model.UpdatePage
import teikengstudio.xmpro.model.xmlyIdentifier
import teikengstudio.xmpro.model.XmlyException
import teikengstudio.xmpro.model.episodeHint
import teikengstudio.xmpro.player.EffectBus
import teikengstudio.xmpro.player.EffectPreset
import teikengstudio.xmpro.player.PlaybackQueueBridge

/** Result bundle of the four independent library requests. */
private data class ListeningLoad(
    val subscriptions: Result<SubscriptionPage>,
    val updates: Result<UpdatePage>,
    val history: Result<List<HistoryRecord>>,
    val favorites: Result<FavoritePage>,
)

@androidx.compose.runtime.Immutable
data class UiState(
    val signedIn: Boolean = false,
    val account: String? = null,
    val query: String = "",
    val searching: Boolean = false,
    val searchError: String? = null,
    val searchKind: String = "album",
    val tracks: List<Track> = emptyList(),
    val albums: List<Album> = emptyList(),
    /** Page the search has loaded so far; 0 before the first answer. */
    val searchPage: Int = 0,
    val searchTotal: Int = 0,
    /** Whether another result page can be requested. */
    val searchMore: Boolean = false,
    val searchLoadingMore: Boolean = false,
    val album: AlbumPage? = null,
    /** Episode window currently shown for the open album, if limited. */
    val albumRangeStart: Int? = null,
    val albumRangeEnd: Int? = null,
    val albumRangeBusy: Boolean = false,
    val albumLoading: Boolean = false,
    /** Where this album was left off, when the cloud history knows about it. */
    val albumResume: HistoryRecord? = null,
    val albumError: String? = null,
    val playing: Track? = null,
    val playingTitle: String? = null,
    val isPlaying: Boolean = false,
    /** Shows the episode recovered from disk; cleared once the player has it. */
    val restoredSession: Boolean = false,
    val durationMs: Long = 0,
    val message: String? = null,
    val channels: List<HomeChannel> = emptyList(),
    /** Channels the user removed from the header; editable in the channel sheet. */
    val hiddenChannels: List<HomeChannel> = emptyList(),
    val channelId: Int = 0,
    val tabs: List<HomeTab> = emptyList(),
    val tabId: Int? = null,
    val sections: List<HomeSection> = emptyList(),
    val homeLoading: Boolean = false,
    val homeError: String? = null,
    val categoryGroups: List<HomeCategoryGroup> = emptyList(),
    val visibleCategories: List<teikengstudio.xmpro.model.HomeCategory> = emptyList(),
    val hiddenCategories: List<teikengstudio.xmpro.model.HomeCategory> = emptyList(),
    val selectedCategoryId: Int = 3,
    val selectedSubcategory: String? = null,
    val categorySort: Int = 1,
    val categoryAlbums: List<Album> = emptyList(),
    val categoryAlbumStats: Map<String, HomeAlbumStats> = emptyMap(),
    val categoryPage: Int = 0,
    val categoryHasMore: Boolean = false,
    val categoryLoading: Boolean = false,
    val categoryLoadingMore: Boolean = false,
    val novelSubcategory: String? = null,
    val novelSort: Int = 1,
    val novelAlbums: List<Album> = emptyList(),
    val novelAlbumStats: Map<String, HomeAlbumStats> = emptyMap(),
    val novelPage: Int = 0,
    val novelHasMore: Boolean = false,
    val novelLoading: Boolean = false,
    val novelLoadingMore: Boolean = false,
    val rankings: List<teikengstudio.xmpro.model.RankingListInfo> = emptyList(),
    val selectedRankingKey: String? = null,
    val rankingAlbums: List<Album> = emptyList(),
    val rankingAlbumStats: Map<String, HomeAlbumStats> = emptyMap(),
    val rankingTotal: Int = 0,
    val rankingPage: Int = 0,
    val rankingHasMore: Boolean = false,
    val rankingLoading: Boolean = false,
    val rankingLoadingMore: Boolean = false,
    val rankingError: String? = null,
    /** Two-tier official ranking clusters (热播/新品/畅销/口碑 × 全站/有声书/相声评书/儿童…). */
    val rankClusters: List<teikengstudio.xmpro.model.RankClusterTab> = emptyList(),
    val selectedRankClusterCode: String? = null,
    val selectedRankCategoryCode: String? = null,
    val clusterRankAlbums: List<Album> = emptyList(),
    val clusterRankStats: Map<String, HomeAlbumStats> = emptyMap(),
    val clusterRankLoading: Boolean = false,
    val clusterRankError: String? = null,
    /** Representative cover thumbnails for subcategory cards (`"$categoryId:$subName"` -> coverUrl). */
    val subcategoryCovers: Map<String, String> = emptyMap(),
    /** Secondary "全部专辑 / 分类专辑" 2-column browser overlay. */
    val albumBrowser: teikengstudio.xmpro.model.AlbumBrowserSpec? = null,
    val browserCategoryId: Int = 0,
    val browserSubcategory: String? = null,
    val browserSort: Int = 1,
    val browserAlbums: List<Album> = emptyList(),
    val browserStats: Map<String, HomeAlbumStats> = emptyMap(),
    val browserPage: Int = 0,
    val browserHasMore: Boolean = false,
    val browserLoading: Boolean = false,
    val browserLoadingMore: Boolean = false,
    val browserError: String? = null,
    val subscriptions: List<SubscriptionItem> = emptyList(),
    val moreSubscriptions: Boolean = false,
    val updates: List<UpdateItem> = emptyList(),
    val moreUpdates: Boolean = false,
    val nextTimeline: Long? = null,
    val history: List<HistoryRecord> = emptyList(),
    val favorites: List<Track> = emptyList(),
    val moreFavorites: Boolean = false,
    val favoritePage: Int = 0,
    val subscriptionPage: Int = 0,
    val listeningLoading: Boolean = false,
    val listeningError: String? = null,
    val accounts: List<AccountSummary> = emptyList(),
    val autoClaim: Boolean = true,    val accountBusy: Boolean = false,
    /** Playback queue and the index of the track that is loaded. */
    val queue: List<Track> = emptyList(),
    /** The unfiltered queue, kept so a range can be re-picked. */
    val queueAll: List<Track> = emptyList(),
    /** Active slice of the queue, if the user narrowed it. */
    val queueFrom: Int? = null,
    val queueTo: Int? = null,
    val queueIndex: Int = 0,
    /** True while the whole album is being pulled into the play list. */
    val queueLoading: Boolean = false,
    val speed: Float = 1f,
    val sleepAtMillis: Long? = null,
    /** Sleep timer that fires when the current episode ends instead of on a clock. */
    val sleepAtTrackEnd: Boolean = false,
    val bookmarks: List<teikengstudio.xmpro.data.Bookmark> = emptyList(),
    /** Requested audio quality (auto / m4a_128 / m4a_64 / mp3_32). */
    val quality: String = "auto",
    /** Trim points as per-thousand of each track, so they fit any episode length. */
    /** App-level playback volume, 0..1. */
    val playVolume: Float = 1f,
    /** Sound preset id, see EffectPreset. */
    val effectPreset: String = "off",
    /** Preset intensity, 0..100. */
    val effectStrength: Int = 50,
    /** Extra volume boost steps above system max volume, 0..10. */
    val volumeBoost: Int = 0,
    /** Bitrate the current stream actually resolved to, e.g. m4a_128. */
    val playingQuality: String = "",
    /** Bitrate tiers reported available by the server for the currently playing track. */
    val playingAvailableQualities: List<String> = emptyList(),
    /** True while seamlessly reloading the active episode at a newly chosen quality. */
    val qualitySwitching: Boolean = false,
    /** About page: mirror choice and the update probe result. */
    val updateMirror: String = "",
    val updateChecking: Boolean = false,
    val updateResult: String? = null,
    val updateUrl: String? = null,
    /** In-app download progress 0..100, or -1 while a mirror hides the length. */
    val updateProgress: Int = -1,
    /** True once the APK is downloaded and waiting for the installer. */
    val updateReady: Boolean = false,
    /** A newer release was found on start-up; the shell offers it as a dialog. */
    val updatePrompt: Boolean = false,
    /** Version label shown in that dialog. */
    val updatePromptTag: String? = null,
    /** Release notes with markdown markers stripped, for the dialog body. */
    val updateNotes: String? = null,
    /** About page switch: probe for a new release on start-up. */
    val autoCheckUpdate: Boolean = true,
    /**
     * Positions remembered locally per album, newest first.
     *
     * The cloud history answers one row per album, so earlier places only exist
     * on this device.
     */
    val albumPositions: Map<String, List<teikengstudio.xmpro.model.PlayPosition>> = emptyMap(),

    /** Chip order of the 听书 tabs; always normalised against [ListeningTabs]. */
    val listeningTabOrder: List<String> = ListeningTabs.defaultOrder,
    /** Offline episodes, mirrored from the download queue. */
    val downloads: List<teikengstudio.xmpro.download.DownloadTask> = emptyList(),
    /** Episodes whose file is complete; list rows show an offline mark. */
    val downloadedIds: Set<String> = emptySet(),
    val skipTrimEnabled: Boolean = false,
    val skipTrimMode: String = teikengstudio.xmpro.player.SmartSkip.MODE_SMART,
    val introSkipSeconds: Int = teikengstudio.xmpro.data.DEFAULT_SKIP_SECONDS,
    val outroSkipSeconds: Int = teikengstudio.xmpro.data.DEFAULT_SKIP_SECONDS,
    /** Active album's playback overrides (skip/speed/volume); null means inheriting global. */
    val albumOverride: teikengstudio.xmpro.data.AlbumPlaybackOverride? = null,
    /** True when automatic head/tail skip is disabled only for the current episode. */
    val episodeSkipDisabled: Boolean = false,
    /** Official Ximalaya recommended intro/outro seconds for the playing album (null if unavailable). */
    val recommendedIntroSeconds: Int? = null,
    val recommendedOutroSeconds: Int? = null,
    val recommendedAlbumId: String = "",
    val recommendedLoading: Boolean = false,
    val dynamicColor: Boolean = false,
    val seedColor: Int = teikengstudio.xmpro.ui.theme.DefaultSeedArgb,
    /** Open social sheet: null closed, otherwise 关注 / 粉丝 / 订阅 / 收藏. */
    /** Anchor homepage overlay opened from a following / fans row. */
    val userPage: teikengstudio.xmpro.model.UserPage? = null,
    val userLoading: Boolean = false,
    val userError: String? = null,
    val socialKind: String? = null,
    /** Episode counts for subscribed albums; the subscription feed omits them. */
    val subscriptionTotals: Map<String, Int> = emptyMap(),
    val socialUsers: List<teikengstudio.xmpro.model.SocialUser> = emptyList(),
    val socialLoading: Boolean = false,
    val favoriteIds: Set<String> = emptySet(),
    /** Comments sheet for the playing track or open album ("track" / "album"). */
    val commentsOpen: Boolean = false,
    val commentsScope: String = "track",
    val commentsHot: Boolean = true,
    val commentsAlbumId: String? = null,
    val comments: List<teikengstudio.xmpro.model.Comment> = emptyList(),
    val commentsLoading: Boolean = false,
    val commentsError: String? = null,
    /** Last page that loaded successfully; 0 before the first reply. */
    val commentsPage: Int = 0,
    val commentsTotal: Int = 0,
    val commentsHasMore: Boolean = false,
    val commentReplies: Map<String, teikengstudio.xmpro.model.CommentRepliesState> = emptyMap(),
    val commentSubmitting: Boolean = false,
    /** AI timed manuscript / plain rich-text transcript sheet for the playing episode. */
    val manuscriptOpen: Boolean = false,
    val manuscript: teikengstudio.xmpro.model.Manuscript? = null,
    val manuscriptLoading: Boolean = false,
    val manuscriptError: String? = null,
    val manuscriptOffsetMs: Long = 0L,
    /** Cover danmaku overlay for the currently playing episode. */
    val danmakuEnabled: Boolean = true,
    val danmakuComments: List<teikengstudio.xmpro.model.Comment> = emptyList(),
    val danmakuTrackNumber: String = "",
)

/**
 * Episodes the album screen should show: everything, or only the selected
 * `albumRangeStart..albumRangeEnd` window.
 */
fun UiState.albumTracks(): List<teikengstudio.xmpro.model.Track> {
    val page = album ?: return emptyList()
    val from = albumRangeStart ?: return page.tracks
    val to = albumRangeEnd ?: Int.MAX_VALUE
    return page.tracks.filterIndexed { index, track ->
        (track.orderNo ?: (index + 1)) in from..to
    }
}

/** Playback speed bounds, shared by the player sheet and the stored setting. */
const val MIN_SPEED = 0.5f
const val MAX_SPEED = 3f
const val SPEED_STEP = 0.05f

/**
 * Clamps a speed to the supported range and snaps it to the sheet's step, so a
 * value restored from storage can never differ from what the slider shows.
 */
fun normalizeSpeed(raw: Float): Float {
    if (!raw.isFinite()) return 1f
    val clamped = raw.coerceIn(MIN_SPEED, MAX_SPEED)
    val snapped = kotlin.math.round(clamped / SPEED_STEP) * SPEED_STEP
    return snapped.coerceIn(MIN_SPEED, MAX_SPEED)
}

class MainViewModel(private val context: Context, private val container: AppContainer) : ViewModel() {
    private var ticker: Job? = null
    private val playback = container.playback
    private val login = XmlyLogin(deviceOverride = container.deviceId)

    /**
     * Bumped on every play request. A slow resolve from an earlier tap must not
     * start over the track the user picked afterwards.
     */
    private var playRequest = 0
    /** True while a track URL is being resolved before the player starts it. */
    private var resolvingPlayRequest = false
    /** Background album pagination job for the active queue. */
    private var extendQueueJob: Job? = null
    /** Album whose episodes are being pulled into the play list. */
    private var queueAlbumId: String? = null
    /** Episode count of that album once the first page reported it. */
    private var queueAlbumTotal = 0
    /** Tracks the episode that already triggered manual outro skip to avoid repeats. */
    private var outroSkippedTrackId: String? = null
    /** Episode-scoped temporary opt-out from automatic head/tail skipping. */
    private var episodeSkipDisabledTrackId: String? = null
    /** Episode that the user manually scrubbed, suppressing automatic outro skip. */
    private var manualSeekTrackId: String? = null
    private val skipSegmentCache = ConcurrentHashMap<String, Pair<AlbumSkipSegment, Long>>()
    private val skipSegmentMissing = ConcurrentHashMap<String, Long>()
    /** Guards the automatic recovery so a dead stream cannot loop for ever. */
    private var recoverTrack: String? = null
    private var recoverAttempts = 0

    private var sessionTrack: Track? = null
    private var sessionStartedAt = 0L

    /** Last fetched cloud history rows for the active account, before local merging. */
    private var cloudHistory: List<HistoryRecord> = emptyList()

    /**
     * Account that started the current session. Progress must be reported to the
     * account that consumed the listening time, not to whatever is active later.
     */
    private var sessionIdentity: String? = null

    private val initialAccounts = container.accounts()

    private val _state = MutableStateFlow(
        UiState(
            // Any stored account counts as signed in; the active one may be unset
            // after a partial import and must not look like a logout.
            signedIn = initialAccounts.isNotEmpty(),
            account = container.activeAccount ?: initialAccounts.firstOrNull()?.identity,
            accounts = initialAccounts,
            autoClaim = container.autoClaim(),
            bookmarks = container.bookmarks(),
            quality = container.playbackQuality(),
            playVolume = container.playVolume(),
            speed = normalizeSpeed(container.playSpeed()),
            effectPreset = container.effectPreset(),
            effectStrength = container.effectStrength(),
            volumeBoost = container.volumeBoost(),
            updateMirror = container.updateMirror(),
            autoCheckUpdate = container.autoCheckUpdate(),
            listeningTabOrder = ListeningTabs.normalize(container.listeningTabOrder()),
            skipTrimEnabled = container.skipTrimEnabled(),
            skipTrimMode = container.skipTrimMode(),
            introSkipSeconds = container.introSkipSeconds(),
            outroSkipSeconds = container.outroSkipSeconds(),
            danmakuEnabled = container.danmakuEnabled(),
            manuscriptOffsetMs = container.manuscriptOffsetMs(),
            dynamicColor = container.dynamicColor(),
            seedColor = container.seedColor(),
        ),
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    /**
     * Playback position, published at the tick rate.
     *
     * It sits outside [UiState] on purpose: the ticker runs twice a second while
     * audio plays, and copying the whole UI state that often invalidated every
     * screen that receives it, including the home feed.
     */
    /** Set for the whole request so two entry points cannot check at once. */
    private var updateCheckInFlight = false

    /**
     * Tag the user waved away in this process.
     *
     * Entering the app asks again, but re-opening the same dialog the user just
     * dismissed is noise; a new release, or a fresh process, asks again.
     */
    private var suppressedUpdateTag: String? = null

    private val _position = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _position.asStateFlow()

    private val danmakuCache = LinkedHashMap<String, List<teikengstudio.xmpro.model.Comment>>()
    private var danmakuJob: Job? = null

    private class PrefetchedAudio(
        val resolved: teikengstudio.xmpro.model.ResolvedAudio,
        val fetchedAtMs: Long,
    )
    private val prefetchedResolved = ConcurrentHashMap<String, PrefetchedAudio>()
    private var prefetchNextJob: Job? = null
    private var prefetchCancel: java.util.concurrent.atomic.AtomicBoolean? = null
    private var lastPrefetchedTrackId: String? = null
    @Volatile
    private var appInForeground: Boolean = true

    fun setAppInForeground(inForeground: Boolean) {
        appInForeground = inForeground
        if (inForeground) {
            val pos = playback.currentPosition()
            if (pos != _position.value) _position.value = pos
        }
    }

    init {
        // Hand the stored preset to the service before anything plays.
        EffectBus.publish(
            EffectPreset.of(container.effectPreset()),
            container.effectStrength(),
            container.volumeBoost(),
        )
        restoreSession()
        // The service owns the player; mirror its state into the UI model.
        viewModelScope.launch {
            playback.error.collect { failure ->
                if (failure != null) recoverPlayback(failure)
            }
        }
        viewModelScope.launch {
            playback.state.collect { player ->
                _state.update { previous ->
                    // The player is empty on a cold start, so its own events
                    // would wipe the restored bar a frame after it appeared.
                    val restored = previous.restoredSession && !playback.hasMedia()
                    previous.copy(
                        playingTitle = player.title ?: previous.playingTitle.takeIf { restored },
                        isPlaying = player.playing,
                        durationMs = when {
                            player.durationMs > 0 -> player.durationMs
                            player.active -> 0
                            else -> previous.durationMs
                        },
                    )
                }
                publishPosition()
                if (player.playing) {
                    playbackRecovered()
                    startTicker()
                } else {
                    ticker?.cancel()
                }
            }
        }
        // The notification and Bluetooth controls live in the service, which owns
        // no queue: episode changes have to come back through the bridge.
        viewModelScope.launch {
            PlaybackQueueBridge.commands.collect { command ->
                when (command) {
                    PlaybackQueueBridge.Command.Next -> next()
                    PlaybackQueueBridge.Command.Previous -> previous()
                }
            }
        }
        // A track that runs to its end stops the player; roll on to the queue's
        // next episode instead of stopping silently. Collect both the in-process
        // service signal (reliable while locked) and the controller fallback.
        viewModelScope.launch { playback.ended.collect { mediaId -> onTrackEnded(mediaId) } }
        viewModelScope.launch { PlaybackQueueBridge.ended.collect { mediaId -> onTrackEnded(mediaId) } }
        viewModelScope.launch {
            container.downloads.tasks.collect { tasks ->
                _state.update {
                    it.copy(
                        downloads = tasks,
                        downloadedIds = tasks
                            .filter { task -> task.state == teikengstudio.xmpro.download.DownloadState.DONE }
                            .map { task -> task.id }
                            .toSet(),
                    )
                }
            }
        }
        viewModelScope.launch { autoClaimLoop() }
        refreshPositions()
        // Silent, at most twice a day: the shell turns a hit into a dialog.
        // Foregrounding asks again, so a warm process cannot skip a release.
        autoCheckUpdateSoon()
        if (initialAccounts.isNotEmpty()) syncProfiles()
    }

    // -------------------------------------------------------------------- home

    private var categorySeq = 0L
    private var novelSeq = 0L
    private var rankClusterSeq = 0L
    private var browserSeq = 0L
    private val subcategoryCoverRequests = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    fun loadHome() {
        _state.update { it.copy(homeLoading = true, homeError = null) }
        viewModelScope.launch {
            try {
                val experience = withContext(Dispatchers.IO) {
                    container.resetConnections()
                    XmlyExperience(container.client(container.activeAccount))
                }
                val channels = withContext(Dispatchers.IO) { experience.channels() }
                if (channels.isEmpty()) throw XmlyException("invalid_home", "首页频道为空")
                val (visible, hidden) = splitChannels(channels)
                val currentChannel = _state.value.channelId
                val selected = if (currentChannel == teikengstudio.xmpro.model.RANKING_CHANNEL_ID) {
                    currentChannel
                } else {
                    currentChannel.takeIf { id -> visible.any { it.pageId == id } }
                        ?: visible.first().pageId
                }
                _state.update {
                    it.copy(channels = visible, hiddenChannels = hidden, channelId = selected)
                }
                if (selected == teikengstudio.xmpro.model.RANKING_CHANNEL_ID) {
                    loadRankings(experience, force = true)
                } else {
                    loadChannel(experience, selected, null)
                }
                loadCategoriesAndFirstPage(experience)
                loadRankClusters(experience, force = false)
            } catch (error: Exception) {
                _state.update { it.copy(homeLoading = false, homeError = describe(error)) }
            }
        }
    }

    /**
     * Applies the stored order/hidden lists to the freshly fetched channels.
     * A channel the server dropped is simply ignored, and hiding everything is
     * treated as "show all" so the header can never end up empty.
     */
    private fun splitChannels(all: List<HomeChannel>): Pair<List<HomeChannel>, List<HomeChannel>> {
        val (order, hidden) = container.channelPreferences()
        val byId = all.associateBy { it.pageId }
        val ordered = order.mapNotNull { byId[it] } + all.filter { it.pageId !in order }
        val visible = ordered.filter { it.pageId !in hidden }
        if (visible.isEmpty()) return ordered to emptyList()
        return visible to ordered.filter { it.pageId in hidden }
    }

    private fun persistChannelLayout(visible: List<HomeChannel>, hidden: List<HomeChannel>) {
        runCatching {
            container.setChannelPreferences(
                order = (visible + hidden).map { it.pageId },
                hidden = hidden.map { it.pageId }.toSet(),
            )
        }
    }

    /** Moves a header channel by [delta] slots (-1 left, +1 right). */
    fun moveChannel(pageId: Int, delta: Int) {
        val current = _state.value
        val list = current.channels.toMutableList()
        val index = list.indexOfFirst { it.pageId == pageId }
        val target = index + delta
        if (index < 0 || target !in list.indices) return
        list.add(target, list.removeAt(index))
        persistChannelLayout(list, current.hiddenChannels)
        _state.update { it.copy(channels = list) }
    }

    /** Removes a channel from the header; the last one cannot be removed. */
    fun hideChannel(pageId: Int) {
        val current = _state.value
        if (current.channels.size <= 1) {
            _state.update { it.copy(message = "至少保留一个频道") }
            return
        }
        val channel = current.channels.firstOrNull { it.pageId == pageId } ?: return
        val visible = current.channels - channel
        val hidden = current.hiddenChannels + channel
        persistChannelLayout(visible, hidden)
        _state.update { it.copy(channels = visible, hiddenChannels = hidden) }
        if (current.channelId == pageId) selectChannel(visible.first().pageId)
    }

    fun showChannel(pageId: Int) {
        val current = _state.value
        val channel = current.hiddenChannels.firstOrNull { it.pageId == pageId } ?: return
        val hidden = current.hiddenChannels - channel
        val visible = current.channels + channel
        persistChannelLayout(visible, hidden)
        _state.update { it.copy(channels = visible, hiddenChannels = hidden) }
    }

    /** Drops the stored customisation and restores the server order. */
    fun resetChannels() {
        runCatching { container.setChannelPreferences(emptyList(), emptySet()) }
        loadHome()
    }

    fun selectChannel(pageId: Int) {
        if (_state.value.channelId == pageId) return
        if (pageId == teikengstudio.xmpro.model.RANKING_CHANNEL_ID) {
            _state.update {
                it.copy(
                    channelId = pageId,
                    homeLoading = false,
                    homeError = null,
                    tabs = emptyList(),
                    tabId = null,
                )
            }
            if (_state.value.rankings.isEmpty() || _state.value.rankingAlbums.isEmpty()) {
                viewModelScope.launch {
                    val experience = withContext(Dispatchers.IO) {
                        XmlyExperience(container.client(container.activeAccount))
                    }
                    loadRankings(experience, force = false)
                }
            }
            return
        }
        _state.update {
            it.copy(channelId = pageId, homeLoading = true, homeError = null, sections = emptyList(), tabId = null)
        }
        viewModelScope.launch {
            runCatching {
                val experience = withContext(Dispatchers.IO) {
                    XmlyExperience(container.client(container.activeAccount))
                }
                loadChannel(experience, pageId, null)
            }.onFailure { error ->
                _state.update { it.copy(homeLoading = false, homeError = describe(error)) }
            }
        }
    }

    private suspend fun loadRankings(experience: XmlyExperience, force: Boolean) {
        _state.update { it.copy(rankingLoading = true, rankingError = null, homeLoading = false) }
        try {
            val lists = if (!force && _state.value.rankings.isNotEmpty()) {
                _state.value.rankings
            } else {
                withContext(Dispatchers.IO) { experience.rankingLists() }
            }
            if (lists.isEmpty()) {
                _state.update { it.copy(rankingLoading = false, rankingError = "暂无可用榜单") }
                return
            }
            val selected = _state.value.selectedRankingKey
                ?.let { key -> lists.firstOrNull { it.key == key } }
                ?: lists.first()
            val page = withContext(Dispatchers.IO) {
                experience.rankingAlbums(selected, page = 1)
            }
            _state.update {
                it.copy(
                    rankings = lists,
                    selectedRankingKey = selected.key,
                    rankingAlbums = page.albums,
                    rankingAlbumStats = page.stats,
                    rankingTotal = page.total,
                    rankingPage = 1,
                    rankingHasMore = page.hasMore,
                    rankingLoading = false,
                    rankingLoadingMore = false,
                    rankingError = null,
                )
            }
        } catch (error: Exception) {
            _state.update {
                it.copy(
                    rankingLoading = false,
                    rankingLoadingMore = false,
                    rankingError = describe(error),
                )
            }
        }
    }

    fun selectRanking(key: String) {
        val current = _state.value
        val target = current.rankings.firstOrNull { it.key == key } ?: return
        if (current.selectedRankingKey == key && current.rankingAlbums.isNotEmpty()) return
        _state.update {
            it.copy(
                selectedRankingKey = key,
                rankingAlbums = emptyList(),
                rankingAlbumStats = emptyMap(),
                rankingTotal = 0,
                rankingPage = 0,
                rankingHasMore = false,
                rankingLoading = true,
                rankingLoadingMore = false,
                rankingError = null,
            )
        }
        viewModelScope.launch {
            try {
                val page = withContext(Dispatchers.IO) {
                    XmlyExperience(container.client(container.activeAccount))
                        .rankingAlbums(target, page = 1)
                }
                if (_state.value.selectedRankingKey != key) return@launch
                _state.update {
                    it.copy(
                        rankingAlbums = page.albums,
                        rankingAlbumStats = page.stats,
                        rankingTotal = page.total,
                        rankingPage = 1,
                        rankingHasMore = page.hasMore,
                        rankingLoading = false,
                    )
                }
            } catch (error: Exception) {
                if (_state.value.selectedRankingKey != key) return@launch
                _state.update {
                    it.copy(rankingLoading = false, rankingError = describe(error))
                }
            }
        }
    }

    fun loadMoreRankingAlbums() {
        val current = _state.value
        if (current.rankingLoading || current.rankingLoadingMore || !current.rankingHasMore) return
        val key = current.selectedRankingKey ?: return
        val target = current.rankings.firstOrNull { it.key == key } ?: return
        val nextPage = current.rankingPage + 1
        _state.update { it.copy(rankingLoadingMore = true) }
        viewModelScope.launch {
            try {
                val page = withContext(Dispatchers.IO) {
                    XmlyExperience(container.client(container.activeAccount))
                        .rankingAlbums(target, page = nextPage)
                }
                if (_state.value.selectedRankingKey != key) return@launch
                _state.update { state ->
                    val existing = state.rankingAlbums.mapTo(mutableSetOf()) { it.id }
                    val merged = state.rankingAlbums + page.albums.filter { existing.add(it.id) }
                    state.copy(
                        rankingAlbums = merged,
                        rankingAlbumStats = state.rankingAlbumStats + page.stats,
                        rankingTotal = page.total.coerceAtLeast(merged.size),
                        rankingPage = nextPage,
                        rankingHasMore = page.hasMore,
                        rankingLoadingMore = false,
                    )
                }
            } catch (error: Exception) {
                if (_state.value.selectedRankingKey != key) return@launch
                _state.update {
                    it.copy(rankingLoadingMore = false, message = describe(error))
                }
            }
        }
    }

    private fun loadRankClusters(experience: XmlyExperience, force: Boolean) {
        viewModelScope.launch {
            val current = _state.value
            if (!force && current.rankClusters.isNotEmpty() && current.clusterRankAlbums.isNotEmpty()) return@launch
            _state.update { it.copy(clusterRankLoading = true, clusterRankError = null) }
            try {
                val clusters = if (!force && current.rankClusters.isNotEmpty()) {
                    current.rankClusters
                } else {
                    withContext(Dispatchers.IO) { experience.rankClusters() }
                }
                if (clusters.isEmpty()) {
                    _state.update { it.copy(clusterRankLoading = false) }
                    return@launch
                }
                val cluster = current.selectedRankClusterCode
                    ?.let { code -> clusters.firstOrNull { it.clusterCode == code } }
                    ?: clusters.first()
                val category = current.selectedRankCategoryCode
                    ?.let { code -> cluster.categories.firstOrNull { it.categoryCode == code } }
                    ?: cluster.categories.first()
                _state.update {
                    it.copy(
                        rankClusters = clusters,
                        selectedRankClusterCode = cluster.clusterCode,
                        selectedRankCategoryCode = category.categoryCode,
                    )
                }
                fetchClusterRankAlbums(cluster.clusterCode, category.categoryCode)
            } catch (error: Exception) {
                _state.update {
                    it.copy(clusterRankLoading = false, clusterRankError = describe(error))
                }
            }
        }
    }

    fun selectRankCluster(clusterCode: String) {
        val current = _state.value
        val cluster = current.rankClusters.firstOrNull { it.clusterCode == clusterCode } ?: return
        val category = current.selectedRankCategoryCode
            ?.let { code -> cluster.categories.firstOrNull { it.categoryCode == code } }
            ?: cluster.categories.first()
        if (current.selectedRankClusterCode == cluster.clusterCode &&
            current.selectedRankCategoryCode == category.categoryCode &&
            current.clusterRankAlbums.isNotEmpty()
        ) {
            return
        }
        _state.update {
            it.copy(
                selectedRankClusterCode = cluster.clusterCode,
                selectedRankCategoryCode = category.categoryCode,
                clusterRankAlbums = emptyList(),
                clusterRankStats = emptyMap(),
                clusterRankLoading = true,
                clusterRankError = null,
            )
        }
        fetchClusterRankAlbums(cluster.clusterCode, category.categoryCode)
    }

    fun selectRankCategory(categoryCode: String) {
        val current = _state.value
        val cluster = current.rankClusters.firstOrNull { it.clusterCode == current.selectedRankClusterCode }
            ?: current.rankClusters.firstOrNull()
            ?: return
        val targetCluster = if (cluster.categories.any { it.categoryCode == categoryCode }) {
            cluster
        } else {
            current.rankClusters.firstOrNull { c -> c.categories.any { it.categoryCode == categoryCode } }
                ?: return
        }
        if (current.selectedRankClusterCode == targetCluster.clusterCode &&
            current.selectedRankCategoryCode == categoryCode &&
            current.clusterRankAlbums.isNotEmpty()
        ) {
            return
        }
        _state.update {
            it.copy(
                selectedRankClusterCode = targetCluster.clusterCode,
                selectedRankCategoryCode = categoryCode,
                clusterRankAlbums = emptyList(),
                clusterRankStats = emptyMap(),
                clusterRankLoading = true,
                clusterRankError = null,
            )
        }
        fetchClusterRankAlbums(targetCluster.clusterCode, categoryCode)
    }

    fun refreshCurrentRank() {
        val current = _state.value
        val cluster = current.selectedRankClusterCode
        val category = current.selectedRankCategoryCode
        if (cluster != null && category != null && current.rankClusters.isNotEmpty()) {
            _state.update { it.copy(clusterRankLoading = true, clusterRankError = null) }
            fetchClusterRankAlbums(cluster, category)
        } else {
            viewModelScope.launch {
                val experience = withContext(Dispatchers.IO) {
                    XmlyExperience(container.client(container.activeAccount))
                }
                loadRankClusters(experience, force = true)
            }
        }
    }

    private fun fetchClusterRankAlbums(clusterCode: String, categoryCode: String) {
        val seq = ++rankClusterSeq
        viewModelScope.launch {
            try {
                val page = withContext(Dispatchers.IO) {
                    XmlyExperience(container.client(container.activeAccount))
                        .clusterRankAlbums(clusterCode, categoryCode)
                }
                if (seq != rankClusterSeq) return@launch
                _state.update {
                    it.copy(
                        clusterRankAlbums = page.albums,
                        clusterRankStats = page.stats,
                        clusterRankLoading = false,
                        clusterRankError = null,
                    )
                }
            } catch (error: Exception) {
                if (seq != rankClusterSeq) return@launch
                _state.update {
                    it.copy(clusterRankLoading = false, clusterRankError = describe(error))
                }
            }
        }
    }

    /** Lazily fetches representative cover thumbnails for visible subcategory cards (cached in memory). */
    fun prefetchSubcategoryCovers(category: teikengstudio.xmpro.model.HomeCategory) {
        val pending = category.subcategories
            .take(16)
            .filter { sub ->
                val key = "${category.id}:${sub.name}"
                key !in _state.value.subcategoryCovers && subcategoryCoverRequests.add(key)
            }
        if (pending.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val experience = XmlyExperience(container.client(container.activeAccount))
            for (batch in pending.chunked(4)) {
                val resolved = coroutineScope {
                    batch.map { sub ->
                        async {
                            val cover = runCatching {
                                experience.categoryAlbums(
                                    categoryId = category.id,
                                    subcategory = sub.name,
                                    sort = 1,
                                    page = 1,
                                    pageSize = 1,
                                ).albums.firstOrNull()?.coverUrl
                            }.getOrNull()
                            ("${category.id}:${sub.name}") to cover
                        }
                    }.awaitAll()
                }
                val hits = resolved.mapNotNull { (k, v) -> v?.let { k to it } }.toMap()
                if (hits.isNotEmpty()) {
                    _state.update { it.copy(subcategoryCovers = it.subcategoryCovers + hits) }
                }
            }
        }
    }

    fun openAlbumBrowser(spec: teikengstudio.xmpro.model.AlbumBrowserSpec) {
        val catId = spec.lockedCategory?.id ?: spec.initialCategoryId
        _state.update {
            it.copy(
                albumBrowser = spec,
                browserCategoryId = catId,
                browserSubcategory = spec.initialSubcategory,
                browserSort = 1,
                browserAlbums = emptyList(),
                browserStats = emptyMap(),
                browserPage = 0,
                browserHasMore = false,
                browserLoading = true,
                browserLoadingMore = false,
                browserError = null,
            )
        }
        fetchBrowserAlbums(catId, spec.initialSubcategory, sort = 1, page = 1, append = false)
    }

    fun closeAlbumBrowser() {
        browserSeq++
        _state.update {
            it.copy(
                albumBrowser = null,
                browserLoading = false,
                browserLoadingMore = false,
                browserError = null,
            )
        }
    }

    fun selectBrowserCategory(categoryId: Int) {
        val current = _state.value
        if (current.browserCategoryId == categoryId && current.browserSubcategory == null && current.browserAlbums.isNotEmpty()) {
            return
        }
        _state.update {
            it.copy(
                browserCategoryId = categoryId,
                browserSubcategory = null,
                browserAlbums = emptyList(),
                browserStats = emptyMap(),
                browserPage = 0,
                browserHasMore = false,
                browserLoading = true,
                browserLoadingMore = false,
                browserError = null,
            )
        }
        fetchBrowserAlbums(categoryId, null, current.browserSort, page = 1, append = false)
    }

    fun selectBrowserSubcategory(subcategory: String?) {
        val current = _state.value
        if (current.browserSubcategory == subcategory && current.browserAlbums.isNotEmpty()) return
        _state.update {
            it.copy(
                browserSubcategory = subcategory,
                browserAlbums = emptyList(),
                browserStats = emptyMap(),
                browserPage = 0,
                browserHasMore = false,
                browserLoading = true,
                browserLoadingMore = false,
                browserError = null,
            )
        }
        fetchBrowserAlbums(current.browserCategoryId, subcategory, current.browserSort, page = 1, append = false)
    }

    fun selectBrowserSort(sort: Int) {
        val current = _state.value
        if (current.browserSort == sort && current.browserAlbums.isNotEmpty()) return
        _state.update {
            it.copy(
                browserSort = sort,
                browserAlbums = emptyList(),
                browserStats = emptyMap(),
                browserPage = 0,
                browserHasMore = false,
                browserLoading = true,
                browserLoadingMore = false,
                browserError = null,
            )
        }
        fetchBrowserAlbums(current.browserCategoryId, current.browserSubcategory, sort, page = 1, append = false)
    }

    fun refreshBrowserAlbums() {
        val current = _state.value
        _state.update { it.copy(browserLoading = true, browserError = null) }
        fetchBrowserAlbums(current.browserCategoryId, current.browserSubcategory, current.browserSort, page = 1, append = false)
    }

    fun loadMoreBrowserAlbums() {
        val current = _state.value
        if (current.browserLoading || current.browserLoadingMore || !current.browserHasMore) return
        _state.update { it.copy(browserLoadingMore = true) }
        fetchBrowserAlbums(
            categoryId = current.browserCategoryId,
            subcategory = current.browserSubcategory,
            sort = current.browserSort,
            page = current.browserPage + 1,
            append = true,
        )
    }

    private fun fetchBrowserAlbums(
        categoryId: Int,
        subcategory: String?,
        sort: Int,
        page: Int,
        append: Boolean,
    ) {
        val seq = ++browserSeq
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    XmlyExperience(container.client(container.activeAccount))
                        .categoryAlbums(
                            categoryId = categoryId,
                            subcategory = subcategory,
                            sort = sort,
                            page = page,
                            pageSize = 20,
                        )
                }
                if (seq != browserSeq) return@launch
                _state.update { state ->
                    val merged = if (append) {
                        val existing = state.browserAlbums.mapTo(mutableSetOf()) { it.id }
                        state.browserAlbums + result.albums.filter { existing.add(it.id) }
                    } else {
                        result.albums
                    }
                    state.copy(
                        browserAlbums = merged,
                        browserStats = if (append) state.browserStats + result.stats else result.stats,
                        browserPage = page,
                        browserHasMore = result.hasMore,
                        browserLoading = false,
                        browserLoadingMore = false,
                        browserError = null,
                    )
                }
            } catch (error: Exception) {
                if (seq != browserSeq) return@launch
                _state.update {
                    it.copy(
                        browserLoading = false,
                        browserLoadingMore = false,
                        browserError = if (!append) describe(error) else null,
                        message = if (append) describe(error) else it.message,
                    )
                }
            }
        }
    }

    fun selectTab(tabId: Int) {
        val pageId = _state.value.channelId
        if (pageId <= 0) return
        _state.update { it.copy(tabId = tabId, homeLoading = true, homeError = null) }
        viewModelScope.launch {
            runCatching {
                val experience = withContext(Dispatchers.IO) {
                    XmlyExperience(container.client(container.activeAccount))
                }
                loadChannel(experience, pageId, tabId)
            }.onFailure { error ->
                _state.update { it.copy(homeLoading = false, homeError = describe(error)) }
            }
        }
    }

    /** A channel with tabs loads its first tab, matching the original client. */
    private fun loadChannel(experience: XmlyExperience, pageId: Int, tabId: Int?) {
        viewModelScope.launch {
            try {
                var content = withContext(Dispatchers.IO) { experience.home(pageId, tabId) }
                var selectedTab = tabId
                if (tabId == null && content.tabs.isNotEmpty()) {
                    selectedTab = content.tabs.first().tabId
                    content = withContext(Dispatchers.IO) { experience.home(pageId, selectedTab) }
                }
                _state.update {
                    it.copy(
                        sections = content.sections,
                        tabs = if (tabId == null) content.tabs else content.tabs.ifEmpty { it.tabs },
                        tabId = selectedTab,
                        homeLoading = false,
                        homeError = null,
                    )
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(homeLoading = false, homeError = describe(error), sections = emptyList())
                }
            }
        }
    }

    private fun loadCategoriesAndFirstPage(experience: XmlyExperience) {
        viewModelScope.launch {
            val currentGroups = _state.value.categoryGroups
            val groups = if (currentGroups.isNotEmpty()) {
                currentGroups
            } else {
                runCatching { withContext(Dispatchers.IO) { experience.categories() } }
                    .getOrDefault(emptyList())
            }
            if (groups.isEmpty()) return@launch
            val allCats = groups.flatMap { it.categories }
            val (visibleCats, hiddenCats) = applyCategoryPreferences(allCats)
            val activeId = _state.value.selectedCategoryId.takeIf { id -> visibleCats.any { it.id == id } }
                ?: visibleCats.firstOrNull { it.id == 3 }?.id
                ?: visibleCats.first().id
            _state.update {
                it.copy(
                    categoryGroups = groups,
                    visibleCategories = visibleCats,
                    hiddenCategories = hiddenCats,
                    selectedCategoryId = activeId,
                )
            }
            fetchCategoryAlbums(
                categoryId = activeId,
                subcategory = _state.value.selectedSubcategory,
                sort = _state.value.categorySort,
                page = 1,
                append = false,
            )
        }
    }

    fun selectCategory(categoryId: Int) {
        if (categoryId <= 0) return
        val current = _state.value
        // If user picks a currently hidden category from the all-categories sheet, restore it automatically.
        if (current.hiddenCategories.any { it.id == categoryId }) {
            showCategory(categoryId)
        }
        if (_state.value.selectedCategoryId == categoryId && _state.value.selectedSubcategory == null && _state.value.categoryAlbums.isNotEmpty()) {
            return
        }
        _state.update {
            it.copy(
                selectedCategoryId = categoryId,
                selectedSubcategory = null,
                categoryAlbums = emptyList(),
                categoryAlbumStats = emptyMap(),
                categoryPage = 0,
                categoryHasMore = false,
                categoryLoading = true,
                categoryLoadingMore = false,
            )
        }
        fetchCategoryAlbums(
            categoryId = categoryId,
            subcategory = null,
            sort = _state.value.categorySort,
            page = 1,
            append = false,
        )
    }

    private fun applyCategoryPreferences(
        all: List<teikengstudio.xmpro.model.HomeCategory>,
    ): Pair<List<teikengstudio.xmpro.model.HomeCategory>, List<teikengstudio.xmpro.model.HomeCategory>> {
        if (all.isEmpty()) return emptyList<teikengstudio.xmpro.model.HomeCategory>() to emptyList()
        val (savedOrder, savedHidden) = runCatching { container.categoryPreferences() }
            .getOrDefault(emptyList<Int>() to emptySet())
        val byId = all.associateBy { it.id }
        val hidden = all.filter { it.id in savedHidden }
        val hiddenIds = hidden.mapTo(mutableSetOf()) { it.id }
        val orderedVisible = buildList {
            for (id in savedOrder) {
                val item = byId[id]
                if (item != null && id !in hiddenIds) add(item)
            }
            val added = mapTo(mutableSetOf()) { it.id }
            for (item in all) {
                if (item.id !in hiddenIds && item.id !in added) add(item)
            }
        }
        return if (orderedVisible.isNotEmpty()) {
            orderedVisible to hidden
        } else {
            all to emptyList()
        }
    }

    private fun persistCategoryLayout(
        visible: List<teikengstudio.xmpro.model.HomeCategory>,
        hidden: List<teikengstudio.xmpro.model.HomeCategory>,
    ) {
        runCatching {
            container.setCategoryPreferences(
                visible.map { it.id },
                hidden.mapTo(mutableSetOf()) { it.id },
            )
        }
    }

    fun moveCategory(categoryId: Int, delta: Int) {
        val current = _state.value
        val list = current.visibleCategories.toMutableList()
        val index = list.indexOfFirst { it.id == categoryId }
        val target = index + delta
        if (index < 0 || target !in list.indices) return
        list.add(target, list.removeAt(index))
        persistCategoryLayout(list, current.hiddenCategories)
        _state.update { it.copy(visibleCategories = list) }
    }

    fun hideCategory(categoryId: Int) {
        val current = _state.value
        if (current.visibleCategories.size <= 1) {
            _state.update { it.copy(message = "至少保留一个分类") }
            return
        }
        val item = current.visibleCategories.firstOrNull { it.id == categoryId } ?: return
        val visible = current.visibleCategories - item
        val hidden = current.hiddenCategories + item
        persistCategoryLayout(visible, hidden)
        _state.update { it.copy(visibleCategories = visible, hiddenCategories = hidden) }
        if (current.selectedCategoryId == categoryId) {
            selectCategory(visible.first().id)
        }
    }

    fun showCategory(categoryId: Int) {
        val current = _state.value
        val item = current.hiddenCategories.firstOrNull { it.id == categoryId } ?: return
        val hidden = current.hiddenCategories - item
        val visible = current.visibleCategories + item
        persistCategoryLayout(visible, hidden)
        _state.update { it.copy(visibleCategories = visible, hiddenCategories = hidden) }
    }

    fun resetCategories() {
        runCatching { container.setCategoryPreferences(emptyList(), emptySet()) }
        val all = _state.value.categoryGroups.flatMap { it.categories }
        _state.update { it.copy(visibleCategories = all, hiddenCategories = emptyList()) }
    }

    fun selectSubcategory(subcategory: String?) {
        if (_state.value.selectedSubcategory == subcategory && _state.value.categoryAlbums.isNotEmpty()) return
        val categoryId = _state.value.selectedCategoryId
        _state.update {
            it.copy(
                selectedSubcategory = subcategory,
                categoryAlbums = emptyList(),
                categoryAlbumStats = emptyMap(),
                categoryPage = 0,
                categoryHasMore = false,
                categoryLoading = true,
                categoryLoadingMore = false,
            )
        }
        fetchCategoryAlbums(
            categoryId = categoryId,
            subcategory = subcategory,
            sort = _state.value.categorySort,
            page = 1,
            append = false,
        )
    }

    fun selectCategorySort(sort: Int) {
        if (_state.value.categorySort == sort) return
        val current = _state.value
        _state.update {
            it.copy(
                categorySort = sort,
                categoryAlbums = emptyList(),
                categoryAlbumStats = emptyMap(),
                categoryPage = 0,
                categoryHasMore = false,
                categoryLoading = true,
                categoryLoadingMore = false,
            )
        }
        fetchCategoryAlbums(
            categoryId = current.selectedCategoryId,
            subcategory = current.selectedSubcategory,
            sort = sort,
            page = 1,
            append = false,
        )
    }

    fun loadMoreCategoryAlbums() {
        val current = _state.value
        if (current.categoryLoading || current.categoryLoadingMore || !current.categoryHasMore) return
        if (current.selectedCategoryId <= 0) return
        _state.update { it.copy(categoryLoadingMore = true) }
        fetchCategoryAlbums(
            categoryId = current.selectedCategoryId,
            subcategory = current.selectedSubcategory,
            sort = current.categorySort,
            page = current.categoryPage + 1,
            append = true,
        )
    }

    fun selectNovelSubcategory(subcategory: String?) {
        if (_state.value.novelSubcategory == subcategory && (subcategory == null || _state.value.novelAlbums.isNotEmpty())) {
            return
        }
        if (subcategory == null) {
            ++novelSeq
            _state.update {
                it.copy(
                    novelSubcategory = null,
                    novelLoading = false,
                    novelLoadingMore = false,
                )
            }
            return
        }
        _state.update {
            it.copy(
                novelSubcategory = subcategory,
                novelAlbums = emptyList(),
                novelAlbumStats = emptyMap(),
                novelPage = 0,
                novelHasMore = false,
                novelLoading = true,
                novelLoadingMore = false,
            )
        }
        fetchNovelAlbums(subcategory = subcategory, sort = _state.value.novelSort, page = 1, append = false)
    }

    fun selectNovelSort(sort: Int) {
        val current = _state.value
        if (current.novelSort == sort) return
        _state.update {
            it.copy(
                novelSort = sort,
                novelAlbums = emptyList(),
                novelAlbumStats = emptyMap(),
                novelPage = 0,
                novelHasMore = false,
                novelLoading = current.novelSubcategory != null,
                novelLoadingMore = false,
            )
        }
        val sub = current.novelSubcategory ?: return
        fetchNovelAlbums(subcategory = sub, sort = sort, page = 1, append = false)
    }

    fun loadMoreNovelAlbums() {
        val current = _state.value
        val sub = current.novelSubcategory ?: return
        if (current.novelLoading || current.novelLoadingMore || !current.novelHasMore) return
        _state.update { it.copy(novelLoadingMore = true) }
        fetchNovelAlbums(subcategory = sub, sort = current.novelSort, page = current.novelPage + 1, append = true)
    }

    private fun fetchNovelAlbums(
        subcategory: String,
        sort: Int,
        page: Int,
        append: Boolean,
    ) {
        val seq = ++novelSeq
        if (!append) _state.update { it.copy(novelLoading = true) }
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val experience = XmlyExperience(container.client(container.activeAccount))
                    experience.categoryAlbums(
                        categoryId = 3,
                        subcategory = subcategory,
                        sort = sort,
                        page = page,
                        pageSize = 20,
                    )
                }
                if (seq != novelSeq) return@launch
                _state.update { current ->
                    val mergedAlbums = if (append) {
                        val existing = current.novelAlbums.mapTo(mutableSetOf()) { it.id }
                        current.novelAlbums + result.albums.filter { existing.add(it.id) }
                    } else {
                        result.albums
                    }
                    val mergedStats = if (append) {
                        current.novelAlbumStats + result.stats
                    } else {
                        result.stats
                    }
                    current.copy(
                        novelAlbums = mergedAlbums,
                        novelAlbumStats = mergedStats,
                        novelPage = page,
                        novelHasMore = result.hasMore,
                        novelLoading = false,
                        novelLoadingMore = false,
                    )
                }
            } catch (error: Exception) {
                if (seq != novelSeq) return@launch
                _state.update {
                    it.copy(
                        novelLoading = false,
                        novelLoadingMore = false,
                        novelHasMore = if (append) false else it.novelHasMore,
                        homeError = if (!append) describe(error) else it.homeError,
                    )
                }
            }
        }
    }

    private fun fetchCategoryAlbums(
        categoryId: Int,
        subcategory: String?,
        sort: Int,
        page: Int,
        append: Boolean,
    ) {
        val seq = ++categorySeq
        if (!append) {
            _state.update { it.copy(categoryLoading = true) }
        }
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val experience = XmlyExperience(container.client(container.activeAccount))
                    experience.categoryAlbums(
                        categoryId = categoryId,
                        subcategory = subcategory,
                        sort = sort,
                        page = page,
                        pageSize = 20,
                    )
                }
                if (seq != categorySeq) return@launch
                _state.update { current ->
                    val mergedAlbums = if (append) {
                        val existing = current.categoryAlbums.mapTo(mutableSetOf()) { it.id }
                        current.categoryAlbums + result.albums.filter { existing.add(it.id) }
                    } else {
                        result.albums
                    }
                    val mergedStats = if (append) {
                        current.categoryAlbumStats + result.stats
                    } else {
                        result.stats
                    }
                    current.copy(
                        categoryAlbums = mergedAlbums,
                        categoryAlbumStats = mergedStats,
                        categoryPage = page,
                        categoryHasMore = result.hasMore,
                        categoryLoading = false,
                        categoryLoadingMore = false,
                    )
                }
            } catch (error: Exception) {
                if (seq != categorySeq) return@launch
                _state.update {
                    it.copy(
                        categoryLoading = false,
                        categoryLoadingMore = false,
                        categoryHasMore = if (append) false else it.categoryHasMore,
                        homeError = if (!append) describe(error) else it.homeError,
                    )
                }
            }
        }
    }

    // ------------------------------------------------------------------ search

    fun search(query: String, kind: String = _state.value.searchKind) {
        if (query.isBlank()) return
        _state.update {
            it.copy(
                query = query,
                searchKind = kind,
                searching = true,
                searchError = null,
                album = null,
                tracks = emptyList(),
                albums = emptyList(),
                searchPage = 0,
                searchTotal = 0,
                searchMore = false,
                searchLoadingMore = false,
            )
        }
        viewModelScope.launch {
            try {
                val page = withContext(Dispatchers.IO) {
                    container.client(container.activeAccount).search(query, kind = kind)
                }
                _state.update {
                    it.copy(
                        searching = false,
                        tracks = page.tracks,
                        albums = page.albums,
                        searchPage = page.page,
                        searchTotal = page.total,
                        searchMore = hasAnotherPage(page, page.tracks.size + page.albums.size),
                    )
                }
            } catch (error: Exception) {
                _state.update { it.copy(searching = false, searchError = describe(error)) }
            }
        }
    }

    /**
     * Appends the next result page.
     *
     * The search endpoint always answered with a single page of 20 rows, so the
     * list simply stopped even when thousands of matches existed. A failure here
     * stays silent: the rows already on screen remain usable and the footer just
     * stops offering more.
     */
    fun searchMore() {
        val snapshot = _state.value
        if (snapshot.query.isBlank() || snapshot.searching || snapshot.searchLoadingMore) return
        if (!snapshot.searchMore) return
        val kind = snapshot.searchKind
        val next = snapshot.searchPage + 1
        _state.update { it.copy(searchLoadingMore = true) }
        viewModelScope.launch {
            try {
                val page = withContext(Dispatchers.IO) {
                    container.client(container.activeAccount)
                        .search(snapshot.query, kind = kind, page = next)
                }
                _state.update { state ->
                    // A keyword typed meanwhile must not be polluted by the page
                    // that was already in flight.
                    if (state.query != snapshot.query || state.searchKind != kind) {
                        state.copy(searchLoadingMore = false)
                    } else {
                        val tracks = (state.tracks + page.tracks).distinctBy { it.id }
                        val albums = (state.albums + page.albums).distinctBy { it.id }
                        val arrived = page.tracks.size + page.albums.size
                        state.copy(
                            tracks = tracks,
                            albums = albums,
                            searchPage = next,
                            searchTotal = page.total,
                            searchLoadingMore = false,
                            searchMore = arrived > 0 && hasAnotherPage(page, tracks.size + albums.size),
                        )
                    }
                }
            } catch (error: Exception) {
                _state.update { it.copy(searchLoadingMore = false, searchMore = false) }
            }
        }
    }

    /** An empty page or an unknown total ends the list. */
    private fun hasAnotherPage(page: SearchPage, loaded: Int): Boolean {
        if (loaded == 0) return false
        if (page.total > 0) return loaded < page.total
        return page.tracks.size + page.albums.size >= page.pageSize
    }

    fun clearSearch() = _state.update {
        it.copy(
            query = "",
            tracks = emptyList(),
            albums = emptyList(),
            searchError = null,
            searchPage = 0,
            searchTotal = 0,
            searchMore = false,
            searchLoadingMore = false,
        )
    }

    private var lastRequestedAlbumId: String? = null
    private var subscriptionTotalsJob: Job? = null

    fun setManuscriptOffsetMs(offsetMs: Long) {
        val clamped = offsetMs.coerceIn(-60_000L, 60_000L)
        _state.update { it.copy(manuscriptOffsetMs = clamped) }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { container.setManuscriptOffsetMs(clamped) }
        }
    }

    fun retryAlbum() {
        val target = lastRequestedAlbumId ?: return
        openAlbum(target)
    }

    fun openAlbum(albumId: String) {
        lastRequestedAlbumId = albumId
        _state.update { it.copy(album = null, albumLoading = true, albumError = null) }
        viewModelScope.launch {
            try {
                val client = container.client(container.activeAccount)
                val (page, resume) = coroutineScope {
                    val detail = async(Dispatchers.IO) { client.album(albumId) }
                    // One extra lookup beside the album fetch; it only decides how
                    // the big play button is labelled, so a failure stays harmless.
                    val where = async(Dispatchers.IO) {
                        runCatching {
                            XmlyHistory(client).newest().firstOrNull {
                                it.track.albumKey == xmlyIdentifier(albumId)
                            }
                        }.getOrNull()
                    }
                    detail.await() to where.await()
                }
                _state.update { it.copy(album = page, albumLoading = false, albumResume = resume) }
            } catch (error: Exception) {
                _state.update { it.copy(albumLoading = false, albumError = describe(error)) }
            }
        }
    }

    fun closeAlbum() = _state.update {
        it.copy(
            album = null,
            albumError = null,
            albumLoading = false,
            albumRangeStart = null,
            albumRangeEnd = null,
            albumRangeBusy = false,
            albumResume = null,
        )
    }

    /**
     * Limits the episode list to `[start]..[end]` and loads whatever album pages
     * that window needs. Long serials run to thousands of episodes while the
     * album endpoint pages 200 at a time, so jumping to 900..1000 has to fetch.
     */
    fun setAlbumRange(start: Int?, end: Int?) {
        val page = _state.value.album ?: return
        if (start == null || end == null) {
            _state.update { it.copy(albumRangeStart = null, albumRangeEnd = null) }
            return
        }
        val total = maxOf(page.total, page.tracks.size)
        val from = start.coerceIn(1, total)
        val to = end.coerceIn(from, total)
        if (page.tracks.size >= to) {
            _state.update { it.copy(albumRangeStart = from, albumRangeEnd = to) }
            return
        }
        _state.update { it.copy(albumRangeStart = from, albumRangeEnd = to, albumRangeBusy = true) }
        viewModelScope.launch {
            try {
                val size = teikengstudio.xmpro.model.XMLY_ALBUM_PAGE_SIZE
                val firstPage = (page.tracks.size / size) + 1
                val lastPage = (to + size - 1) / size
                val merged = withContext(Dispatchers.IO) {
                    val client = container.client(container.activeAccount)
                    var tracks = page.tracks
                    for (index in firstPage..lastPage) {
                        val next = client.album(page.album.id, page = index)
                        tracks = (tracks + next.tracks).distinctBy { track -> track.id }
                    }
                    tracks.sortedBy { track -> track.orderNo ?: Int.MAX_VALUE }
                }
                _state.update { current ->
                    val existing = current.album ?: return@update current
                    current.copy(
                        album = teikengstudio.xmpro.model.AlbumPage(
                            album = existing.album,
                            tracks = merged,
                            page = existing.page,
                            pageSize = existing.pageSize,
                            total = existing.total,
                        ),
                        albumRangeBusy = false,
                    )
                }
            } catch (error: Exception) {
                _state.update { it.copy(albumRangeBusy = false, message = describe(error)) }
            }
        }
    }

    // ------------------------------------------------------------------ player

    fun play(track: Track, resumePositionMs: Long = 0) = playQueue(listOf(track), 0, resumePositionMs)

    /**
     * Plays [track] together with the album page it belongs to.
     *
     * Both history entries and search results only carry a single episode, so
     * playing them directly left the queue with one item: next/previous did
     * nothing and playback stopped at the end. The containing page is loaded
     * instead, which keeps neighbouring episodes reachable; the page is found
     * from the episode ordinal so no extra lookup is needed first.
     */
    fun playInAlbum(track: Track, resumePositionMs: Long = 0) {
        val album = track.albumKey
        if (album.isEmpty()) {
            play(track, resumePositionMs)
            return
        }
        // A history row carries no ordinal, but its title usually spells one out;
        // that hint lets the lookup ask for one page instead of walking the album.
        val hint = track.orderNo ?: track.episode ?: episodeHint(track.title)
        // The lookup takes a round trip, so a second tap can land while the
        // first one is still in flight. Taking a token here means the late
        // answer is dropped instead of hijacking playback.
        val request = ++playRequest
        viewModelScope.launch {
            val located = runCatching {
                withContext(Dispatchers.IO) {
                    val client = container.client(container.activeAccount)
                    val data = client.albumPageWith(album, track.id, hint) ?: return@withContext null
                    val index = data.tracks.indexOfFirst { it.id == track.id }
                    if (index >= 0) Triple(data.tracks, index, data) else null
                }
            }.getOrNull()
            if (request != playRequest) return@launch
            if (located != null) {
                // The page holds a slice; the rest of the album is pulled in by
                // the queue loader once playback starts.
                playQueue(located.first, located.second, resumePositionMs)
            } else {
                // Album lookup failed or the episode is gone: keep the single
                // track playable rather than dropping the tap.
                play(track, resumePositionMs)
            }
        }
    }

    /**
     * Loads the remaining catalogue pages and widens the queue to the album.
     *
     * Batches are merged one at a time so the list grows while the user watches
     * it, and every merge re-checks that playback has not moved elsewhere.
     */
    /**
     * Pulls the whole album into the play list.
     *
     * Playing one episode used to leave the queue holding only the page it came
     * from, so a 1500-episode serial offered a hundred entries. Every entry
     * point now ends up here: the album is paged in the background, three pages
     * at a time, and each arrival widens the list around the playing episode.
     */
    private fun ensureFullAlbumQueue(albumId: String) {
        if (albumId.isEmpty()) return
        val current = _state.value
        if (queueAlbumId == albumId && extendQueueJob?.isActive == true) return
        if (queueAlbumId == albumId && queueAlbumTotal > 0 && current.queueAll.size >= queueAlbumTotal) return
        extendQueueJob?.cancel()
        queueAlbumId = albumId
        queueAlbumTotal = 0
        extendQueueJob = viewModelScope.launch {
            _state.update { it.copy(queueLoading = true) }
            try {
                val client = container.client(container.activeAccount)
                val first = withContext(Dispatchers.IO) { client.album(albumId, page = 1) }
                if (queueAlbumId != albumId) return@launch
                val pageSize = first.pageSize.coerceAtLeast(1)
                val total = first.total
                val pages = ((total + pageSize - 1) / pageSize).coerceAtMost(MAX_ALBUM_PAGES)
                val loaded = sortedMapOf(1 to first.tracks)
                mergePages(loaded).takeIf { it.isNotEmpty() }?.let { extendQueue(albumId, it) }
                if (pages > 1) {
                    for (batch in (2..pages).chunked(QUEUE_PAGE_FETCH)) {
                        val results = batch.map { index ->
                            index to runCatching {
                                withContext(Dispatchers.IO) { client.album(albumId, page = index) }
                            }.getOrNull()
                        }
                        for ((index, data) in results) {
                            if (data != null) loaded[index] = data.tracks
                        }
                        val merged = mergePages(loaded)
                        if (merged.isNotEmpty()) extendQueue(albumId, merged)
                    }
                }
                queueAlbumTotal = total
            } catch (_: Exception) {
                // Paging can fail on a flaky network; the episodes that did
                // arrive stay, and the next play retries the missing ones.
            } finally {
                _state.update { it.copy(queueLoading = false) }
            }
        }
    }

    /** Flattens the loaded pages in order, dropping episodes seen twice. */
    private fun mergePages(pages: Map<Int, List<Track>>): List<Track> {
        val seen = HashSet<String>()
        val out = ArrayList<Track>()
        for (page in pages.keys.sorted()) {
            for (track in pages.getValue(page)) {
                if (seen.add(track.id)) out += track
            }
        }
        return out
    }

    /** Swaps in a longer album list without touching playback. */
    private fun extendQueue(albumId: String, tracks: List<Track>) {
        val current = _state.value
        val anchorId = current.queue.getOrNull(current.queueIndex)?.id ?: current.playing?.id ?: return
        val belongs = (current.queueAll + current.queue).any { it.albumKey == albumId }
        if (!belongs) return
        val index = tracks.indexOfFirst { it.id == anchorId }
        if (index < 0) return
        val from = current.queueFrom
        val to = current.queueTo
        val window = if (from != null && to != null) {
            tracks.filter { track ->
                val order = track.orderNo ?: (tracks.indexOf(track) + 1)
                order in from..to
            }
        } else {
            tracks
        }
        if (window.isEmpty()) return
        val windowIndex = window.indexOfFirst { it.id == anchorId }.coerceAtLeast(0)
        android.util.Log.i("XMProQueue", "extendQueue apply: all=${tracks.size} window=${window.size} idx=$windowIndex anchor=$anchorId")
        _state.update {
            it.copy(queueAll = tracks, queue = window, queueIndex = windowIndex)
        }
        publishQueue()
    }

    /** Plays [track] inside [queue] so next/previous walk the same list. */
    fun playQueue(queue: List<Track>, index: Int, resumePositionMs: Long = 0) {
        val track = queue.getOrNull(index) ?: return
        val previous = _state.value
        val keepFull = previous.queueAll.isNotEmpty() && (queue === previous.queue || queue === previous.queueAll)
        val keepRange = keepFull && queue === previous.queue
        if (!keepFull) {
            val sameAlbum = previous.playing?.albumKey?.isNotEmpty() == true &&
                previous.playing.albumKey == track.albumKey
            if (!sameAlbum) extendQueueJob?.cancel()
        }
        android.util.Log.i("XMProQueue", "playQueue in=${queue.size} idx=$index keepFull=$keepFull keepRange=$keepRange prevAll=${previous.queueAll.size} prevQueue=${previous.queue.size}")
        lastPlayStartedAt = System.currentTimeMillis()
        outroSkippedTrackId = null
        episodeSkipDisabledTrackId = null
        manualSeekTrackId = null
        // Report the outgoing track before the player swaps media.
        if (sessionTrack != null && sessionTrack?.id != track.id) {
            syncProgress()
        } else if (sessionTrack == null && previous.playing != null && previous.playing.id != track.id) {
            // Cold-start restored sessions have no active sessionTrack yet; still
            // remember the previous book locally before switching away.
            val prevPosSec = (_position.value / 1000.0).coerceAtLeast(0.0)
            runCatching { container.rememberPosition(previous.playing, prevPosSec) }
            refreshPositions()
        }
        _state.update {
            if (keepFull) {
                it.copy(
                    message = null,
                    queue = queue,
                    queueFrom = if (keepRange) it.queueFrom else null,
                    queueTo = if (keepRange) it.queueTo else null,
                    queueIndex = index,
                )
            } else {
                it.copy(
                    message = null,
                    queue = queue,
                    queueAll = queue,
                    queueFrom = null,
                    queueTo = null,
                    queueIndex = index,
                )
            }
        }
        val request = ++playRequest
        resolvingPlayRequest = true
        cancelPrefetch()
        viewModelScope.launch {
            try {
                val quality = _state.value.quality
                // A downloaded episode plays from disk: no resolution round trip,
                // no signed URL to expire, and it works with no network at all.
                val local = container.downloads.localFile(track.id)
                var url = local?.toURI()?.toString().orEmpty()
                var played = track
                var label = if (local != null) "本地文件" else ""
                var availableQualities: List<String> = emptyList()
                if (local == null) {
                    val resolved = resolveTrackWithRetry(track.number, quality, request)
                        ?: return@launch
                    url = resolved.url
                    played = fillTrackMetadata(resolved.track, fallback = track)
                    label = resolved.actualQuality
                    availableQualities = resolved.availableQualities
                }
                // A newer tap already won; drop this result instead of overriding it.
                if (request != playRequest) return@launch
                val albumKey = played.albumKey.ifEmpty { track.albumKey }
                val override = container.albumOverride(albumKey)
                val effectiveSkip = resolveEffectiveSkip(albumKey, override)
                val effectiveSpeed = normalizeSpeed(override?.speed ?: container.playSpeed())
                val effectiveVolume = (override?.volume ?: container.playVolume()).coerceIn(0f, 1f)
                val cachedSegment = cachedSkipSegment(albumKey)
                val needsSmartLookup = albumKey.isNotEmpty() &&
                    cachedSegment == null &&
                    !isSkipSegmentMissing(albumKey) &&
                    effectiveSkip.enabled &&
                    effectiveSkip.mode == teikengstudio.xmpro.player.SmartSkip.MODE_SMART
                val segment = if (cachedSegment != null) {
                    cachedSegment
                } else if (needsSmartLookup) {
                    kotlinx.coroutines.withTimeoutOrNull(800L) { ensureSkipSegment(albumKey) }
                } else {
                    null
                }
                if (segment == null && albumKey.isNotEmpty() && !isSkipSegmentMissing(albumKey)) {
                    viewModelScope.launch {
                        val fetched = ensureSkipSegment(albumKey)
                        if (_state.value.playing?.albumKey == albumKey) {
                            applyRecommendedSkipState(albumKey, fetched)
                        }
                    }
                }
                applyRecommendedSkipState(albumKey, segment, effectiveSkip)
                // The resolve payload does not always carry the length, but the
                // catalogue entry does; the notification needs it to show a total.
                val durationSeconds = played.duration.takeIf { it > 0 }
                    ?: queue.getOrNull(index)?.duration
                    ?: 0.0
                val introPlan = if (resumePositionMs > 0) {
                    IntroSeekPlan(startMs = resumePositionMs, notice = null, disableEpisode = false)
                } else {
                    planIntroSeek(durationSeconds, albumKey, effectiveSkip)
                }
                if (introPlan.disableEpisode) {
                    episodeSkipDisabledTrackId = played.id
                }
                val startAt = introPlan.startMs
                playback.setVolume(effectiveVolume)
                playback.setSpeed(effectiveSpeed)
                playback.start(
                    url = url,
                    title = played.title,
                    artist = listOfNotNull(
                        played.album.takeIf { it.isNotEmpty() },
                        played.artist.takeIf { it.isNotEmpty() },
                    ).joinToString(" · "),
                    artworkUrl = played.coverUrl,
                    mediaId = played.id,
                    durationMs = (durationSeconds * 1000).toLong(),
                    startPositionMs = startAt,
                    cacheKey = if (local == null) "track_${played.id}_${label.ifEmpty { quality }}" else null,
                ) {
                    if (request != playRequest) return@start
                    resolvingPlayRequest = false
                    sessionTrack = played
                    sessionStartedAt = teikengstudio.xmpro.api.ServerClock.now()
                    sessionIdentity = container.activeAccount
                    if (introPlan.notice != null) {
                        teikengstudio.xmpro.data.AppLogger.record("SKIP", "${played.title}: ${introPlan.notice}")
                    }
                    _state.update {
                        it.copy(
                            playing = played,
                            playingQuality = label,
                            playingAvailableQualities = availableQualities,
                            qualitySwitching = false,
                            restoredSession = false,
                            speed = effectiveSpeed,
                            playVolume = effectiveVolume,
                            albumOverride = override,
                            episodeSkipDisabled = introPlan.disableEpisode,
                            manuscript = if (it.manuscript?.trackId == played.number) it.manuscript else null,
                            manuscriptError = null,
                            message = introPlan.notice ?: it.message,
                        )
                    }
                    prefetchDanmaku(played.number)
                    publishQueue()
                    persistSession(startAt.toLong())
                    // Whatever the entry point was, the play list becomes the
                    // whole album from here on.
                    played.albumKey.takeIf { it.isNotEmpty() }?.let { ensureFullAlbumQueue(it) }
                    // Record the switch immediately: leaving the app straight
                    // after picking another episode must still move the cloud
                    // history, and the exit write may not survive the process.
                    syncProgress()
                }
            } catch (error: Exception) {
                if (request == playRequest) {
                    resolvingPlayRequest = false
                    PlaybackQueueBridge.notifyTransitionFinished()
                    _state.update { state ->
                        val fallback = state.playing?.id?.let { id ->
                            state.queue.indexOfFirst { it.id == id }.takeIf { it >= 0 }
                        } ?: state.queueIndex
                        state.copy(queueIndex = fallback, message = describe(error))
                    }
                }
            }
        }
    }

    /**
     * Retries transient network errors when resolving an episode URL so a brief
     * radio wake-up stall while the screen is locked does not abort playback.
     */
    private suspend fun resolveTrackWithRetry(
        trackNumber: String,
        quality: String,
        request: Int,
    ): teikengstudio.xmpro.model.ResolvedAudio? {
        val dataSaver = container.isCellularNetwork()
        val cacheKey = prefetchCacheKey(trackNumber, quality, dataSaver)
        val cached = prefetchedResolved.remove(cacheKey)
        if (cached != null && System.currentTimeMillis() - cached.fetchedAtMs < PREFETCH_TTL_MS) {
            android.util.Log.i("XMProPower", "prefetch resolve hit track=$trackNumber")
            return cached.resolved
        }
        var lastError: Exception? = null
        val delays = longArrayOf(0L, 1_000L, 2_500L)
        for ((attempt, waitMs) in delays.withIndex()) {
            if (waitMs > 0) delay(waitMs)
            if (request != playRequest) return null
            try {
                return withContext(Dispatchers.IO) {
                    val client = container.client(container.activeAccount)
                    if (attempt > 0) client.invalidateResolvedAudio(trackNumber)
                    client.resolve(
                        trackNumber,
                        quality,
                        preferDataSaver = dataSaver,
                        bypassCache = attempt > 0,
                    )
                }
            } catch (error: Exception) {
                lastError = error
                if (error !is java.io.IOException) throw error
            }
        }
        throw lastError ?: java.io.IOException("resolve failed")
    }

    private fun prefetchCacheKey(trackNumber: String, quality: String, dataSaver: Boolean): String =
        "$trackNumber|$quality|$dataSaver|${container.activeAccount.orEmpty()}"

    private fun cancelPrefetch() {
        prefetchCancel?.set(true)
        prefetchCancel = null
        prefetchNextJob?.cancel()
        prefetchNextJob = null
    }

    private fun maybePrefetchNext(current: UiState, positionMs: Long, durationMs: Long) {
        if (resolvingPlayRequest || !current.isPlaying) return
        val shouldTrigger = positionMs >= 15_000L || (durationMs > 0L && durationMs - positionMs <= 90_000L)
        if (!shouldTrigger) return
        val (list, base) = activeQueueAndIndex(current)
        val nextTrack = list.getOrNull(base + 1) ?: return
        if (lastPrefetchedTrackId == nextTrack.id) return
        if (container.downloads.localFile(nextTrack.id) != null) {
            lastPrefetchedTrackId = nextTrack.id
            return
        }
        lastPrefetchedTrackId = nextTrack.id
        val quality = current.quality
        val dataSaver = container.isCellularNetwork()
        val key = prefetchCacheKey(nextTrack.number, quality, dataSaver)
        val existing = prefetchedResolved[key]
        if (existing != null && System.currentTimeMillis() - existing.fetchedAtMs < PREFETCH_TTL_MS) {
            return
        }
        cancelPrefetch()
        val cancelFlag = java.util.concurrent.atomic.AtomicBoolean(false)
        prefetchCancel = cancelFlag
        prefetchNextJob = viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val resolved = container.client(container.activeAccount)
                    .resolve(nextTrack.number, quality, preferDataSaver = dataSaver)
                if (cancelFlag.get()) return@launch
                prefetchedResolved[key] = PrefetchedAudio(resolved, System.currentTimeMillis())
                while (prefetchedResolved.size > 6) {
                    val oldest = prefetchedResolved.entries.minByOrNull { it.value.fetchedAtMs }?.key ?: break
                    prefetchedResolved.remove(oldest)
                }
                val audioCacheKey = "track_${resolved.track.id}_${resolved.actualQuality.ifEmpty { quality }}"
                teikengstudio.xmpro.player.AudioCache.prefetch(
                    context = context,
                    url = resolved.url,
                    cacheKey = audioCacheKey,
                    cancel = cancelFlag,
                )
            }
        }
    }

    /** Plays the currently opened album from [track]'s position. */
    /**
     * Restricts the play queue to one slice of episodes.
     *
     * The queue keeps the slice it was built from, so a second pick still works
     * after the first one narrowed it. Playback stays on the same episode when it
     * falls inside the new slice, otherwise it starts at the slice's first item.
     */
    fun setQueueRange(start: Int?, end: Int?) {
        val current = _state.value
        val full = current.queueAll.ifEmpty { current.queue }
        if (full.isEmpty()) return
        if (start == null || end == null) {
            val index = full.indexOfFirst { it.id == current.playing?.id }.coerceAtLeast(0)
            _state.update { it.copy(queueAll = full, queue = full, queueIndex = index, queueFrom = null, queueTo = null) }
            publishQueue()
            return
        }
        val window = full.filter { track ->
            val order = track.orderNo ?: (full.indexOf(track) + 1)
            order in start..end
        }
        if (window.isEmpty()) return
        val index = window.indexOfFirst { it.id == current.playing?.id }.coerceAtLeast(0)
        _state.update {
            it.copy(queueAll = full, queue = window, queueIndex = index, queueFrom = start, queueTo = end)
        }
        publishQueue()
    }

    /** Removes a single item from the active queue without interrupting other episodes. */
    fun removeFromQueue(index: Int) {
        val current = _state.value
        val target = current.queue.getOrNull(index) ?: return
        if (current.queue.size <= 1) {
            stopPlayback()
            return
        }
        val nextQueue = current.queue.toMutableList().apply { removeAt(index) }
        val nextAll = current.queueAll.filterNot { it.id == target.id }
        val playingId = current.playing?.id
        if (playingId == target.id) {
            val nextIndex = index.coerceAtMost(nextQueue.lastIndex)
            _state.update { it.copy(queue = nextQueue, queueAll = nextAll, queueIndex = nextIndex) }
            publishQueue()
            playQueue(nextQueue, nextIndex)
            return
        }
        val nextIndex = nextQueue.indexOfFirst { it.id == playingId }.coerceAtLeast(0)
        _state.update { it.copy(queue = nextQueue, queueAll = nextAll, queueIndex = nextIndex) }
        publishQueue()
    }

    /** Reverses the current play queue while keeping the active episode anchored. */
    fun reverseQueue() {
        val current = _state.value
        if (current.queue.size <= 1) return
        val reversed = current.queue.asReversed()
        val reversedAll = current.queueAll.asReversed()
        val playingId = current.playing?.id
        val nextIndex = reversed.indexOfFirst { it.id == playingId }.coerceAtLeast(0)
        _state.update {
            it.copy(
                queue = reversed,
                queueAll = reversedAll,
                queueIndex = nextIndex,
                message = "已倒序排列播放列表",
            )
        }
        publishQueue()
    }

    fun playAlbum(track: Track) {
        val tracks = _state.value.albumTracks().ifEmpty { listOf(track) }
        playQueue(tracks, tracks.indexOf(track).coerceAtLeast(0))
    }

    /**
     * Starts the album where it was left off.
     *
     * The remembered episode is often outside the loaded page, so the containing
     * page is fetched when the visible list does not hold it.
     */
    fun playAlbumFrom(track: Track, resumePositionMs: Long = 0) {
        val tracks = _state.value.albumTracks()
        val index = tracks.indexOfFirst { it.id == track.id }
        if (index >= 0) playQueue(tracks, index, resumePositionMs) else playInAlbum(track, resumePositionMs)
    }

    /** Plays the "listening updates" feed from [track]'s position. */
    fun playUpdates(track: Track) {
        val tracks = _state.value.updates.map { it.track }
        val index = tracks.indexOfFirst { it.id == track.id }
        // The feed can drop an episode between the tap and the play; playing
        // the album around it is far better than ignoring the tap.
        if (index < 0) playInAlbum(track) else playQueue(tracks, index)
    }

    /**
     * Resolves the authoritative queue and index to step from.
     *
     * Anchoring on [UiState.playing] prevents stale indices or a browsed range
     * slice (that does not contain the playing episode) from jumping far ahead.
     */
    private fun activeQueueAndIndex(current: UiState): Pair<List<Track>, Int> {
        val playingId = current.playing?.id
        if (!resolvingPlayRequest && playingId != null) {
            val inSlice = current.queue.indexOfFirst { it.id == playingId }
            if (inSlice >= 0) return current.queue to inSlice
            val inFull = current.queueAll.indexOfFirst { it.id == playingId }
            if (inFull >= 0) return current.queueAll to inFull
        }
        return current.queue to current.queueIndex
    }

    fun next() {
        val current = _state.value
        val (list, base) = activeQueueAndIndex(current)
        val index = base + 1
        if (index >= list.size) {
            PlaybackQueueBridge.notifyTransitionFinished()
            _state.update { it.copy(message = "已是最后一集") }
            return
        }
        playQueue(list, index)
    }

    /**
     * Steps to the previous episode.
     *
     * This used to rewind the current episode when it had been playing for more
     * than five seconds, which made the previous button in the app, on the lock
     * screen and in the ColorOS media card look broken: it never moved back a
     * book chapter. Rewinding is what the -10s button is for.
     */
    fun previous() {
        val current = _state.value
        val (list, base) = activeQueueAndIndex(current)
        val index = base - 1
        if (index < 0) {
            playback.seekTo(0)
            PlaybackQueueBridge.notifyTransitionFinished()
            return
        }
        playQueue(list, index)
    }

    fun skipBy(deltaMs: Long) {
        playback.skipBy(deltaMs)
        publishPosition()
    }

    /** Mirrors the queue into the service so notification buttons know the bounds. */
    private fun publishQueue() {
        val current = _state.value
        val (list, index) = activeQueueAndIndex(current)
        PlaybackQueueBridge.publish(
            PlaybackQueueBridge.Snapshot(
                index = index,
                size = list.size,
                tracks = list,
                playingId = current.playing?.id,
            ),
        )
    }

    private var lastAdvanceAt = 0L

    /** When the last play request was issued, to ignore the outgoing item's ENDED. */
    private var lastPlayStartedAt = 0L

    /**
     * Rolls onto the next episode when one finishes on its own.
     *
     * The trim ticker advances at the tail as well, so the first caller wins and
     * the other one is dropped instead of skipping an episode.
     */
    private fun onTrackEnded(mediaId: String?) {
        val current = _state.value
        if (current.queue.isEmpty() && current.queueAll.isEmpty()) return
        if (resolvingPlayRequest) return
        val now = System.currentTimeMillis()
        // Swapping media makes the player report ENDED for the item that is
        // leaving; rolling on then would jump straight past the episode the user
        // just picked.
        if (mediaId != null && current.playing != null && mediaId != current.playing?.id) return
        if (now - lastPlayStartedAt < 1500L) return
        if (now - lastAdvanceAt < 2000L) return
        lastAdvanceAt = now
        syncProgress()
        if (current.sleepAtTrackEnd) {
            PlaybackQueueBridge.notifyTransitionFinished()
            pauseForSleep("本集播完，已停止播放")
            return
        }
        val (list, base) = activeQueueAndIndex(current)
        if (base < list.lastIndex) {
            playQueue(list, base + 1)
        } else {
            PlaybackQueueBridge.notifyTransitionFinished()
            _state.update { it.copy(isPlaying = false) }
        }
    }

    fun setDanmakuEnabled(enabled: Boolean) {
        container.setDanmakuEnabled(enabled)
        _state.update { it.copy(danmakuEnabled = enabled) }
        if (enabled) {
            val number = _state.value.playing?.number.orEmpty()
            if (number.isNotEmpty() && _state.value.danmakuTrackNumber != number) {
                prefetchDanmaku(number)
            }
        } else {
            danmakuJob?.cancel()
            danmakuJob = null
        }
    }

    private fun prefetchDanmaku(number: String) {
        if (number.isEmpty() || !_state.value.danmakuEnabled) return
        danmakuCache[number]?.let { cached ->
            _state.update { it.copy(danmakuComments = cached, danmakuTrackNumber = number) }
            return
        }
        danmakuJob?.cancel()
        _state.update {
            if (it.danmakuTrackNumber == number) it
            else it.copy(danmakuComments = emptyList(), danmakuTrackNumber = number)
        }
        val identity = container.activeAccount
        danmakuJob = viewModelScope.launch {
            val fetched = runCatching {
                withContext(Dispatchers.IO) {
                    container.client(identity).trackComments(number, page = 1, pageSize = 30)
                }
            }.getOrNull() ?: return@launch
            cacheDanmaku(number, fetched.comments)
            _state.update { state ->
                if (state.playing?.number == number) {
                    state.copy(danmakuComments = fetched.comments, danmakuTrackNumber = number)
                } else {
                    state
                }
            }
        }
    }

    private fun cacheDanmaku(number: String, list: List<teikengstudio.xmpro.model.Comment>) {
        if (number.isEmpty()) return
        danmakuCache.remove(number)
        danmakuCache[number] = list
        while (danmakuCache.size > 30) {
            val oldest = danmakuCache.keys.firstOrNull() ?: break
            danmakuCache.remove(oldest)
        }
    }

    // ------------------------------------------------------------------ comments

    /** Opens the comment sheet for whatever is playing (defaults to track scope). */
    fun openComments() {
        val track = _state.value.playing ?: return
        _state.update {
            it.copy(
                commentsOpen = true,
                commentsScope = "track",
                commentsAlbumId = track.albumKey.ifEmpty { null },
                comments = emptyList(),
                commentsPage = 0,
                commentsTotal = 0,
                commentsHasMore = false,
                commentsError = null,
                commentReplies = emptyMap(),
            )
        }
        loadComments(track.number, 1)
    }

    /** Opens the album-level ("全书") comment sheet for [albumId]. */
    fun openAlbumComments(albumId: String) {
        val clean = albumId.trim()
        if (clean.isEmpty()) return
        _state.update {
            it.copy(
                commentsOpen = true,
                commentsScope = "album",
                commentsAlbumId = clean,
                comments = emptyList(),
                commentsPage = 0,
                commentsTotal = 0,
                commentsHasMore = false,
                commentsError = null,
                commentReplies = emptyMap(),
            )
        }
        loadAlbumComments(clean, 1, _state.value.commentsHot)
    }

    fun setCommentsScope(scope: String) {
        val normalized = if (scope == "album") "album" else "track"
        val current = _state.value
        if (current.commentsScope == normalized && current.comments.isNotEmpty()) return
        if (normalized == "album") {
            val albumId = current.commentsAlbumId
                ?: current.playing?.albumKey?.takeIf { it.isNotEmpty() }
                ?: current.album?.album?.id
                ?: return
            _state.update {
                it.copy(
                    commentsScope = "album",
                    commentsAlbumId = albumId,
                    comments = emptyList(),
                    commentsPage = 0,
                    commentsTotal = 0,
                    commentsHasMore = false,
                    commentsError = null,
                    commentReplies = emptyMap(),
                )
            }
            loadAlbumComments(albumId, 1, current.commentsHot)
        } else {
            val track = current.playing ?: return
            _state.update {
                it.copy(
                    commentsScope = "track",
                    comments = emptyList(),
                    commentsPage = 0,
                    commentsTotal = 0,
                    commentsHasMore = false,
                    commentsError = null,
                    commentReplies = emptyMap(),
                )
            }
            loadComments(track.number, 1)
        }
    }

    fun setCommentsHot(hot: Boolean) {
        val current = _state.value
        if (current.commentsHot == hot && current.comments.isNotEmpty()) return
        val albumId = current.commentsAlbumId
            ?: current.album?.album?.id
            ?: current.playing?.albumKey?.takeIf { it.isNotEmpty() }
            ?: return
        _state.update {
            it.copy(
                commentsHot = hot,
                comments = emptyList(),
                commentsPage = 0,
                commentsTotal = 0,
                commentsHasMore = false,
                commentsError = null,
                commentReplies = emptyMap(),
            )
        }
        loadAlbumComments(albumId, 1, hot)
    }

    fun closeComments() { _state.update { it.copy(commentsOpen = false) } }

    /** Expands or collapses the full paginated replies thread under [commentId]. */
    fun toggleCommentReplies(commentId: String) {
        if (commentId.isEmpty()) return
        val existing = _state.value.commentReplies[commentId]
        if (existing != null && existing.expanded) {
            _state.update {
                it.copy(commentReplies = it.commentReplies + (commentId to existing.copy(expanded = false)))
            }
            return
        }
        if (existing != null && existing.items.isNotEmpty()) {
            _state.update {
                it.copy(commentReplies = it.commentReplies + (commentId to existing.copy(expanded = true)))
            }
            return
        }
        loadCommentReplies(commentId, page = 1)
    }

    /** Loads the next page of replies under [commentId]. */
    fun loadMoreCommentReplies(commentId: String) {
        val existing = _state.value.commentReplies[commentId] ?: return
        if (existing.loading || !existing.hasMore) return
        loadCommentReplies(commentId, page = existing.page + 1)
    }

    private fun loadCommentReplies(commentId: String, page: Int) {
        val current = _state.value
        val scope = current.commentsScope
        val targetId = if (scope == "album") {
            current.commentsAlbumId
                ?: current.album?.album?.id
                ?: current.playing?.albumKey
                ?: return
        } else {
            current.playing?.number ?: return
        }
        val prev = current.commentReplies[commentId] ?: teikengstudio.xmpro.model.CommentRepliesState()
        _state.update {
            it.copy(
                commentReplies = it.commentReplies + (
                    commentId to prev.copy(expanded = true, loading = true, error = null)
                ),
            )
        }
        val identity = container.activeAccount
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val client = container.client(identity)
                    if (scope == "album") {
                        client.albumCommentReplies(targetId, commentId, page = page)
                    } else {
                        client.trackCommentReplies(targetId, commentId, page = page)
                    }
                }
                _state.update { state ->
                    val cur = state.commentReplies[commentId] ?: prev
                    val merged = if (page == 1) {
                        result.comments
                    } else {
                        val seen = cur.items.map { it.id }.toHashSet()
                        cur.items + result.comments.filter { it.id.isEmpty() || seen.add(it.id) }
                    }
                    state.copy(
                        commentReplies = state.commentReplies + (
                            commentId to cur.copy(
                                items = merged,
                                page = result.page,
                                total = result.total.coerceAtLeast(merged.size),
                                hasMore = result.hasMore && result.comments.isNotEmpty(),
                                loading = false,
                                expanded = true,
                                error = null,
                            )
                        ),
                    )
                }
            } catch (error: Exception) {
                _state.update { state ->
                    val cur = state.commentReplies[commentId] ?: prev
                    state.copy(
                        commentReplies = state.commentReplies + (
                            commentId to cur.copy(loading = false, error = describe(error))
                        ),
                    )
                }
            }
        }
    }

    /** Posts a track comment or reply to [parentId], then reloads the affected thread. */
    fun postTrackComment(content: String, parentId: String? = null) {
        val current = _state.value
        val track = current.playing ?: return
        if (current.commentSubmitting) return
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return
        val identity = container.activeAccount
        if (identity == null) {
            _state.update { it.copy(message = "请先登录后再发表评论") }
            return
        }
        _state.update { it.copy(commentSubmitting = true) }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    container.client(identity).createTrackComment(track.number, trimmed, parentId)
                }
                _state.update { it.copy(commentSubmitting = false, message = "评论已发送") }
                if (!parentId.isNullOrEmpty()) {
                    loadCommentReplies(parentId, page = 1)
                } else {
                    loadComments(track.number, 1)
                }
            } catch (error: Exception) {
                _state.update { it.copy(commentSubmitting = false, message = describe(error)) }
            }
        }
    }

    /** Deletes the current account's own track comment and removes it from the list. */
    fun deleteTrackComment(commentId: String) {
        val current = _state.value
        val track = current.playing ?: return
        val identity = container.activeAccount
        if (identity == null) {
            _state.update { it.copy(message = "请先登录后再删除评论") }
            return
        }
        val myUid = current.accounts.firstOrNull { it.active }?.uid.orEmpty()
        val target = current.comments.firstOrNull { it.id == commentId }
        if (target != null && myUid.isNotEmpty() && target.uid.isNotEmpty() && target.uid != myUid) {
            _state.update { it.copy(message = "只能删除当前账号自己的评论") }
            return
        }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    container.client(identity).deleteTrackComment(track.number, commentId)
                }
                _state.update { state ->
                    state.copy(
                        comments = state.comments.filterNot { it.id == commentId },
                        commentsTotal = (state.commentsTotal - 1).coerceAtLeast(0),
                        commentReplies = state.commentReplies - commentId,
                        message = "评论已删除",
                    )
                }
            } catch (error: Exception) {
                _state.update { it.copy(message = describe(error)) }
            }
        }
    }

    // ---------------------------------------------------------------- manuscript

    /** Opens the AI timed manuscript / plain transcript sheet for the active track. */
    fun openManuscript() {
        val track = _state.value.playing ?: return
        val cached = _state.value.manuscript?.takeIf { it.trackId == track.number }
        _state.update {
            it.copy(
                manuscriptOpen = true,
                manuscript = cached,
                manuscriptError = null,
            )
        }
        if (cached == null) {
            loadManuscript(track.number, track.albumKey, forceRefresh = false)
        }
    }

    fun closeManuscript() {
        _state.update { it.copy(manuscriptOpen = false) }
    }

    fun refreshManuscript() {
        val track = _state.value.playing ?: return
        loadManuscript(track.number, track.albumKey, forceRefresh = true)
    }

    private fun loadManuscript(trackNumber: String, albumId: String, forceRefresh: Boolean) {
        _state.update { it.copy(manuscriptLoading = true, manuscriptError = null) }
        val identity = container.activeAccount
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    container.client(identity).fetchManuscript(
                        trackNumber = trackNumber,
                        albumId = albumId,
                        forceRefresh = forceRefresh,
                    )
                }
                _state.update { state ->
                    if (state.playing?.number != trackNumber) {
                        state.copy(manuscriptLoading = false)
                    } else {
                        state.copy(
                            manuscript = result,
                            manuscriptLoading = false,
                            manuscriptError = null,
                        )
                    }
                }
            } catch (error: Exception) {
                _state.update { state ->
                    if (state.playing?.number != trackNumber) {
                        state.copy(manuscriptLoading = false)
                    } else {
                        state.copy(
                            manuscriptLoading = false,
                            manuscriptError = describe(error),
                        )
                    }
                }
            }
        }
    }

    fun notifyMessage(text: String) {
        _state.update { it.copy(message = text) }
    }

    fun loadMoreComments() {
        val current = _state.value
        if (current.commentsLoading || !current.commentsHasMore) return
        if (current.commentsScope == "album") {
            val albumId = current.commentsAlbumId ?: return
            loadAlbumComments(albumId, current.commentsPage + 1, current.commentsHot)
        } else {
            val track = current.playing ?: return
            loadComments(track.number, current.commentsPage + 1)
        }
    }

    fun retryComments() {
        val current = _state.value
        if (current.commentsScope == "album") {
            val albumId = current.commentsAlbumId ?: return
            loadAlbumComments(albumId, 1, current.commentsHot)
        } else {
            val track = current.playing ?: return
            loadComments(track.number, 1)
        }
    }

    private fun loadAlbumComments(albumId: String, page: Int, hot: Boolean) {
        val identity = container.activeAccount
        _state.update { it.copy(commentsLoading = true, commentsError = null) }
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    container.client(identity).albumComments(albumId, page = page, hot = hot)
                }
                _state.update { state ->
                    if (state.commentsScope != "album" || state.commentsAlbumId != albumId || state.commentsHot != hot) {
                        return@update state
                    }
                    state.copy(
                        comments = if (page <= 1) result.comments else state.comments + result.comments,
                        commentsPage = result.page,
                        commentsTotal = result.total,
                        commentsHasMore = result.hasMore,
                        commentsLoading = false,
                        commentsError = null,
                    )
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(commentsLoading = false, commentsError = describe(error))
                }
            }
        }
    }

    private fun loadComments(number: String, page: Int) {
        val identity = container.activeAccount
        _state.update { it.copy(commentsLoading = true, commentsError = null) }
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    container.client(identity).trackComments(number, page)
                }
                if (page <= 1) cacheDanmaku(number, result.comments)
                _state.update { state ->
                    val syncDanmaku = page <= 1 && state.playing?.number == number
                    state.copy(
                        comments = if (page <= 1) result.comments else state.comments + result.comments,
                        commentsPage = result.page,
                        commentsTotal = result.total,
                        commentsHasMore = result.hasMore,
                        commentsLoading = false,
                        commentsError = null,
                        danmakuComments = if (syncDanmaku) result.comments else state.danmakuComments,
                        danmakuTrackNumber = if (syncDanmaku) number else state.danmakuTrackNumber,
                    )
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(commentsLoading = false, commentsError = describe(error))
                }
            }
        }
    }

    /** Applies a speed picked in the player sheet and remembers it globally (or clears album override). */
    fun setSpeed(speed: Float) {
        val value = normalizeSpeed(speed)
        playback.setSpeed(value)
        container.setPlaySpeed(value)
        val albumKey = _state.value.playing?.albumKey.orEmpty()
        val existing = if (albumKey.isNotEmpty()) container.albumOverride(albumKey) else null
        if (existing?.speed != null) {
            val next = existing.copy(speed = null)
            runCatching { container.setAlbumOverride(albumKey, next) }
            _state.update { it.copy(speed = value, albumOverride = next.takeIf { o -> !o.isEmpty }) }
        } else {
            _state.update { it.copy(speed = value) }
        }
    }

    /** Sets or clears a per-album playback speed override for the playing album. */
    fun setAlbumSpeed(speed: Float?) {
        val albumKey = _state.value.playing?.albumKey.orEmpty()
        if (albumKey.isEmpty()) {
            if (speed != null) setSpeed(speed)
            return
        }
        val normalized = speed?.let { normalizeSpeed(it) }
        val base = container.albumOverride(albumKey) ?: teikengstudio.xmpro.data.AlbumPlaybackOverride()
        val next = base.copy(speed = normalized)
        runCatching { container.setAlbumOverride(albumKey, next) }
        val effective = normalized ?: normalizeSpeed(container.playSpeed())
        playback.setSpeed(effective)
        _state.update {
            it.copy(
                speed = effective,
                albumOverride = next.takeIf { o -> !o.isEmpty },
                message = if (normalized != null) "已为本专辑保存倍速" else "已恢复继承全局倍速",
            )
        }
    }

    /** Switches the sound preset; the service listens on [EffectBus]. */
    fun setEffect(preset: String) {
        val resolved = EffectPreset.of(preset)
        val strength = _state.value.effectStrength
        container.setEffect(resolved.id, strength)
        EffectBus.publish(resolved, strength)
        _state.update { it.copy(effectPreset = resolved.id) }
    }

    fun setEffectStrength(strength: Int) {
        val value = strength.coerceIn(0, 100)
        val preset = EffectPreset.of(_state.value.effectPreset)
        container.setEffect(preset.id, value)
        EffectBus.publish(preset, value)
        _state.update { it.copy(effectStrength = value) }
    }

    /** Adjusts extra software volume boost (0..10 steps above system max). */
    fun setVolumeBoost(level: Int) {
        val value = level.coerceIn(0, teikengstudio.xmpro.player.MAX_VOLUME_BOOST)
        container.setVolumeBoost(value)
        EffectBus.publishVolumeBoost(value)
        _state.update { it.copy(volumeBoost = value) }
    }

    /**
     * Writes the current progress before the app leaves the foreground.
     *
     * The cloud history was only written on pause, on a track change and by the
     * 60 second ticker, so closing the app during the first minute of an episode
     * recorded nothing at all.
     */
    fun onAppBackgrounded() {
        setAppInForeground(false)
        if (sessionTrack == null) return
        syncProgress()
    }

    /**
     * Reloads only the cloud history.
     *
     * The history tab shows what other episodes and albums were just played, so
     * it has to be re-read when the tab opens or the app returns; the full
     * listening refresh would also re-download subscriptions and favourites.
     */
    fun refreshHistory() {
        if (!_state.value.signedIn) return
        val identity = container.activeAccount ?: return
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { XmlyHistory(container.client(identity)).records() } }
                .onSuccess { records ->
                    cloudHistory = records
                    _state.update {
                        it.copy(history = teikengstudio.xmpro.data.HistoryMerger.merge(records, it.albumPositions))
                    }
                }
        }
    }

    /** Reloads the cloud history after the app returns to the foreground. */
    fun onAppForegrounded() {
        setAppInForeground(true)
        viewModelScope.launch(Dispatchers.IO) { container.resetConnections() }
        refreshHistory()
        autoCheckUpdateSoon()
    }

    /**
     * Runs the silent update check when the throttle allows it.
     *
     * The check used to live in `init` only, so an app that stayed in memory
     * never asked again and the user had to check by hand.
     */
    private fun autoCheckUpdateSoon() {
        if (!UpdateCheck.due(true, container.updateCheckedAt(), System.currentTimeMillis())) {
            return
        }
        viewModelScope.launch {
            delay(2_000)
            // Re-read: a manual check may have finished during the wait.
            if (!UpdateCheck.due(true, container.updateCheckedAt(), System.currentTimeMillis())) {
                return@launch
            }
            checkUpdate(silent = true)
        }
    }

    // ------------------------------------------------------------------ offline

    fun downloadTracks(tracks: List<Track>, quality: String? = null) {
        if (tracks.isEmpty()) return
        val known = _state.value.downloads.map { it.id }.toSet()
        val added = tracks.count { it.id !in known }
        // Album page rows carry no album title; take it from the open album.
        val open = _state.value.album?.album
        val named = tracks.map { track ->
            if (track.album.isNotEmpty() || open == null || open.title.isEmpty() || track.albumKey != open.id) {
                track
            } else {
                Track(
                    rawId = track.number,
                    title = track.title,
                    artist = track.artist,
                    album = open.title,
                    albumId = track.albumKey,
                    duration = track.duration,
                    orderNo = track.orderNo,
                    episode = track.episode,
                    isPaid = track.isPaid,
                    isAuthorized = track.isAuthorized,
                    coverUrl = track.coverUrl,
                    intro = track.intro,
                    raw = track.raw,
                )
            }
        }
        container.downloads.enqueue(named, quality)
        _state.update {
            it.copy(
                message = if (added > 0) "已加入 $added 个下载任务" else "这些剧集已在下载列表",
            )
        }
    }

    fun pauseDownload(id: String) = container.downloads.pause(id)

    fun resumeDownload(id: String) = container.downloads.resume(id)

    fun removeDownload(id: String) = container.downloads.remove(id)

    fun pauseDownloads(ids: List<String>) = container.downloads.pause(ids)

    fun resumeDownloads(ids: List<String>) = container.downloads.resume(ids)

    fun removeDownloads(ids: List<String>) = container.downloads.remove(ids)

    fun clearFinishedDownloads() {
        container.downloads.clearFinished()
        _state.update { it.copy(message = "已清理完成的下载") }
    }

    fun clearAllDownloads() {
        container.downloads.clearAll()
        _state.update { it.copy(message = "已清空所有下载") }
    }

    /**
     * Deletes rows from the cloud history.
     *
     * The service accepts one record per call, so they go out in order and the
     * list only drops the rows the service confirmed; on failure the rest stay
     * visible instead of pretending they are gone.
     */
    fun deleteHistory(records: List<HistoryRecord>) {
        if (records.isEmpty()) return
        val identity = container.activeAccount ?: return
        viewModelScope.launch {
            val cloudIds = cloudHistory.map { it.track.id }.toSet()
            val removedIds = mutableSetOf<String>()
            val removedAlbums = mutableSetOf<String>()
            val removedNumbers = mutableSetOf<String>()
            var failure: String? = null
            withContext(Dispatchers.IO) {
                val history = XmlyHistory(container.client(identity))
                for (record in records) {
                    if (record.track.id in cloudIds) {
                        try {
                            history.delete(record)
                        } catch (error: Exception) {
                            failure = describe(error)
                            break
                        }
                    }
                    removedIds += record.track.id
                    if (record.track.albumKey.isNotEmpty()) removedAlbums += record.track.albumKey
                    if (record.track.number.isNotEmpty()) removedNumbers += record.track.number
                }
            }
            if (removedIds.isNotEmpty()) {
                cloudHistory = cloudHistory.filterNot {
                    it.track.id in removedIds ||
                        (it.track.albumKey.isNotEmpty() && it.track.albumKey in removedAlbums)
                }
                runCatching { container.removePositions(removedAlbums, removedNumbers) }
                refreshPositions()
            }
            _state.update { current ->
                current.copy(
                    history = teikengstudio.xmpro.data.HistoryMerger.merge(cloudHistory, current.albumPositions),
                    message = failure ?: "已删除 ${removedIds.size} 条历史记录",
                )
            }
        }
    }

    /**
     * Sleep timer by minutes; null cancels it.
     *
     * The deadline is stored and compared by the position ticker instead of
     * being a sleeping coroutine: a delayed job is postponed by doze and would
     * fire long after the user expects it.
     */
    fun setSleepTimer(minutes: Int?) {
        if (minutes == null) {
            cancelSleepTimer()
            return
        }
        val deadline = System.currentTimeMillis() + minutes * 60_000L
        _state.update {
            it.copy(
                sleepAtMillis = deadline,
                sleepAtTrackEnd = false,
                message = "${minutes} 分钟后停止播放",
            )
        }
    }

    /** Stops after the current episode instead of at a fixed time. */
    fun setSleepAtTrackEnd() {
        _state.update {
            it.copy(sleepAtMillis = null, sleepAtTrackEnd = true, message = "本集播完后停止播放")
        }
    }

    fun cancelSleepTimer() {
        _state.update {
            if (it.sleepAtMillis == null && !it.sleepAtTrackEnd) {
                it
            } else {
                it.copy(sleepAtMillis = null, sleepAtTrackEnd = false, message = "已关闭定时")
            }
        }
    }

    /** Applies an expired sleep timer: true when playback was stopped. */
    private fun sleepTimerExpired(current: UiState): Boolean {
        val deadline = current.sleepAtMillis ?: return false
        if (System.currentTimeMillis() < deadline) return false
        pauseForSleep("定时关闭已触发")
        return true
    }

    /**
     * Pauses instead of tearing the player down.
     *
     * Stopping would clear the current episode, so the user would come back to
     * "尚未选择声音" and have to find the book again; pausing keeps the bar,
     * the queue and the position where they left off.
     */
    private fun pauseForSleep(message: String) {
        if (_state.value.isPlaying) {
            playback.toggle()
            syncProgress()
            persistSession()
            sessionStartedAt = System.currentTimeMillis()
        }
        _state.update {
            it.copy(
                isPlaying = false,
                restoredSession = false,
                sleepAtMillis = null,
                sleepAtTrackEnd = false,
                message = message,
            )
        }
        ticker?.cancel()
    }

    /**
     * Re-resolves the stream and resumes where it stopped.
     *
     * Half of the "it paused by itself" reports are a stream that stopped
     * answering: the signed URL had expired, or the connection dropped while
     * the screen was off. Re-resolving is what the user's own tap would do, so
     * it happens automatically; two failures in a row are reported instead of
     * retrying for ever.
     */
    private fun recoverPlayback(failure: teikengstudio.xmpro.player.PlaybackController.Failure) {
        val current = _state.value
        val track = current.playing
        if (track == null) {
            _state.update { it.copy(message = failure.message) }
            return
        }
        if (recoverTrack != track.id) {
            recoverTrack = track.id
            recoverAttempts = 0
        }
        if (recoverAttempts >= MAX_PLAYBACK_RECOVERIES) {
            _state.update { it.copy(message = failure.message) }
            return
        }
        recoverAttempts++
        _state.update { it.copy(message = "播放中断，正在恢复…") }
        val resumeAt = failure.positionMs
        // A short pause first: a socket that dropped for a second is back by
        // then, and re-resolving immediately would just fail again and use up
        // the budget.
        viewModelScope.launch {
            delay(RECOVERY_DELAY_MS)
            val latest = _state.value
            // The user may have moved on while this was waiting.
            if (latest.playing?.id != track.id || latest.isPlaying) return@launch
            val index = latest.queue.indexOfFirst { it.id == track.id }
            if (index >= 0) {
                playQueue(latest.queue, index, resumeAt)
            } else {
                play(track, resumeAt)
            }
        }
    }

    /** Clears the recovery budget once playback is healthy again. */
    private fun playbackRecovered() {
        recoverTrack = null
        recoverAttempts = 0
    }

    /** Adds or removes the playing track from favourites. */
    fun toggleFavoriteOfPlaying() {
        val track = _state.value.playing ?: return
        setFavorite(track, track.id !in _state.value.favoriteIds)
    }

    fun togglePlayback() {
        val current = _state.value
        val restored = current.playing
        // Nothing is loaded right after a cold start, so the first tap has to
        // resolve the episode again instead of toggling an empty player.
        if (restored != null && !playback.hasMedia()) {
            val at = _position.value.takeIf { it > 0 }
                ?: runCatching { container.playSession()?.positionMs }.getOrNull()
                ?: 0L
            val index = current.queue.indexOfFirst { it.id == restored.id }
            if (index >= 0) playQueue(current.queue, index, at) else play(restored, at)
            return
        }
        val wasPlaying = current.isPlaying
        playback.toggle()
        if (wasPlaying) {
            // Pausing ends one listening interval; resuming starts a new one.
            syncProgress()
            persistSession()
            sessionStartedAt = System.currentTimeMillis()
        }
    }

    fun seekTo(positionMs: Long) {
        // Record manual scrub so automatic outro skip does not fight the user.
        manualSeekTrackId = _state.value.playing?.id
        playback.seekTo(positionMs)
        persistSession(positionMs)
        // The ticker is cancelled while paused, so the bar would freeze otherwise.
        publishPosition()
    }

    /**
     * Rebuilds the bar from the snapshot the previous run left behind.
     *
     * Nothing is loaded and nothing plays; the bar and the player page simply
     * show the episode that was interrupted, with its progress, so carrying on
     * is one tap instead of finding the book again.
     */
    private fun restoreSession() {
        val session = runCatching { container.playSession() }.getOrNull() ?: return
        // Whatever this process already has beats a snapshot from last time.
        if (_state.value.playing != null) return
        _state.update {
            it.copy(
                playing = session.track,
                playingTitle = session.track.title.ifEmpty { session.track.album },
                playingQuality = session.quality,
                queue = session.queue,
                queueAll = session.queue,
                queueIndex = session.index,
                durationMs = (session.track.duration * 1000).toLong().coerceAtLeast(0),
                restoredSession = true,
            )
        }
        _position.value = session.positionMs
        publishQueue()
        prefetchDanmaku(session.track.number)
    }

    /** Writes the snapshot the next launch restores the bar from. */
    private fun persistSession(positionMs: Long = playback.currentPosition()) {
        val current = _state.value
        val track = current.playing ?: return
        if (current.queue.isEmpty()) return
        runCatching {
            container.savePlaySession(
                teikengstudio.xmpro.data.PlaySession(
                    track = track,
                    queue = current.queue,
                    index = current.queueIndex.coerceIn(0, current.queue.lastIndex),
                    positionMs = positionMs.coerceAtLeast(0),
                    quality = current.playingQuality,
                ),
            )
        }
    }

    /** Current position snapshot for the progress bar. */
    private fun publishPosition() {
        if (!playback.hasMedia() && _state.value.restoredSession) return
        val position = playback.currentPosition()
        if (position != _position.value) _position.value = position
    }

    fun stopPlayback() {
        lastAdvanceAt = 0L
        resolvingPlayRequest = false
        outroSkippedTrackId = null
        extendQueueJob?.cancel()
        // Cancel any in-flight resolve so stopping cannot be undone by a late reply.
        playRequest++
        syncProgress()
        sessionTrack = null
        sessionStartedAt = 0
        sessionIdentity = null
        playback.stop()
        ticker?.cancel()
        extendQueueJob?.cancel()
        queueAlbumId = null
        queueAlbumTotal = 0
        _position.value = 0L
        runCatching { container.savePlaySession(null) }
        _state.update {
            it.copy(
                playing = null,
                playingQuality = "",
                playingAvailableQualities = emptyList(),
                qualitySwitching = false,
                restoredSession = false,
                queueLoading = false,
                danmakuComments = emptyList(),
                danmakuTrackNumber = "",
            )
        }
        PlaybackQueueBridge.publish(PlaybackQueueBridge.Snapshot(index = 0, size = 0))
        PlaybackQueueBridge.notifyTransitionFinished()
    }

    // ---------------------------------------------------------------- settings

    fun setQuality(quality: String, applyImmediately: Boolean = false) {
        val normalized = quality.lowercase()
        runCatching { container.setPlaybackQuality(normalized) }
        cancelPrefetch()
        _state.update { it.copy(quality = normalized) }
        if (!applyImmediately) return

        val track = _state.value.playing ?: return
        if (container.downloads.localFile(track.id) != null || _state.value.playingQuality == "本地文件") {
            _state.update { it.copy(message = "已设为默认音质，当前播放为离线文件") }
            return
        }
        reloadTrackForQuality(track, normalized)
    }

    /**
     * Seamlessly reloads the active online episode at [quality] from the current
     * playback position without disturbing the queue or danmaku stream.
     */
    private fun reloadTrackForQuality(track: Track, quality: String) {
        val resumePos = _position.value.coerceAtLeast(0L)
        val request = ++playRequest
        resolvingPlayRequest = true
        _state.update { it.copy(qualitySwitching = true, message = null) }
        viewModelScope.launch {
            try {
                val resolved = resolveTrackWithRetry(track.number, quality, request)
                    ?: return@launch
                if (request != playRequest) return@launch
                val played = fillTrackMetadata(resolved.track, fallback = track)
                val label = resolved.actualQuality
                val durationSeconds = played.duration.takeIf { it > 0 }
                    ?: (_state.value.durationMs / 1000.0).takeIf { it > 0 }
                    ?: 0.0
                playback.setVolume(_state.value.playVolume)
                playback.setSpeed(_state.value.speed)
                playback.start(
                    url = resolved.url,
                    title = played.title,
                    artist = listOfNotNull(
                        played.album.takeIf { it.isNotEmpty() },
                        played.artist.takeIf { it.isNotEmpty() },
                    ).joinToString(" · "),
                    artworkUrl = played.coverUrl,
                    mediaId = played.id,
                    durationMs = (durationSeconds * 1000).toLong(),
                    startPositionMs = resumePos,
                    cacheKey = "track_${played.id}_${label.ifEmpty { quality }}",
                ) {
                    if (request != playRequest) return@start
                    resolvingPlayRequest = false
                    sessionTrack = played
                    sessionStartedAt = teikengstudio.xmpro.api.ServerClock.now()
                    sessionIdentity = container.activeAccount
                    val short = qualityShortLabel(label).ifEmpty { label }
                    val codec = formatQuality(label)
                    val desc = if (codec.isNotEmpty() && short != codec) "$short ($codec)" else short.ifEmpty { codec }
                    val msg = if (quality != "auto" && label != quality) {
                        "本集暂不支持该档位，已切至 $desc"
                    } else {
                        "已切换至 $desc"
                    }
                    _state.update {
                        it.copy(
                            playing = played,
                            playingQuality = label,
                            playingAvailableQualities = resolved.availableQualities,
                            qualitySwitching = false,
                            restoredSession = false,
                            message = msg,
                        )
                    }
                    persistSession(resumePos)
                }
            } catch (error: Exception) {
                if (request == playRequest) {
                    resolvingPlayRequest = false
                    _state.update { it.copy(qualitySwitching = false, message = describe(error)) }
                }
            }
        }
    }

    fun setSkipTrim(
        enabled: Boolean = _state.value.skipTrimEnabled,
        intro: Int = _state.value.introSkipSeconds,
        outro: Int = _state.value.outroSkipSeconds,
        mode: String = _state.value.skipTrimMode,
    ) {
        val head = intro.coerceIn(0, teikengstudio.xmpro.data.MAX_SKIP_SECONDS)
        val tail = outro.coerceIn(0, teikengstudio.xmpro.data.MAX_SKIP_SECONDS)
        val trimmed = mode.ifEmpty { teikengstudio.xmpro.player.SmartSkip.MODE_SMART }
        runCatching { container.setSkipTrim(enabled, head, tail, trimmed) }
        val activeAlbum = _state.value.playing?.albumKey.orEmpty()
        val effective = resolveEffectiveSkip(activeAlbum)
        val hasOfficial = activeAlbum.isNotEmpty() && cachedSkipSegment(activeAlbum)?.hasAnySkip == true
        teikengstudio.xmpro.player.SmartSkip.setMode(effective.mode)
        // When official recommended timestamps exist for this album, use exact
        // seek/advance rather than silence chopping.
        teikengstudio.xmpro.player.SmartSkip.setEnabled(effective.enabled && !hasOfficial)
        _state.update {
            it.copy(
                skipTrimEnabled = enabled,
                skipTrimMode = trimmed,
                introSkipSeconds = head,
                outroSkipSeconds = tail,
            )
        }
        if (effective.enabled && effective.mode == teikengstudio.xmpro.player.SmartSkip.MODE_SMART && activeAlbum.isNotEmpty() && !hasOfficial) {
            viewModelScope.launch {
                val seg = ensureSkipSegment(activeAlbum)
                applyRecommendedSkipState(activeAlbum, seg, effective)
            }
        }
    }

    /** Saves a per-album head/tail skip override for the currently playing album. */
    fun setAlbumSkipTrim(enabled: Boolean, intro: Int, outro: Int, mode: String) {
        val albumKey = _state.value.playing?.albumKey.orEmpty()
        if (albumKey.isEmpty()) {
            setSkipTrim(enabled, intro, outro, mode)
            return
        }
        val head = intro.coerceIn(0, teikengstudio.xmpro.data.MAX_SKIP_SECONDS)
        val tail = outro.coerceIn(0, teikengstudio.xmpro.data.MAX_SKIP_SECONDS)
        val trimmed = if (mode == teikengstudio.xmpro.player.SmartSkip.MODE_MANUAL) {
            teikengstudio.xmpro.player.SmartSkip.MODE_MANUAL
        } else {
            teikengstudio.xmpro.player.SmartSkip.MODE_SMART
        }
        val base = container.albumOverride(albumKey) ?: teikengstudio.xmpro.data.AlbumPlaybackOverride()
        val next = base.copy(
            skipEnabled = enabled,
            skipMode = trimmed,
            introSeconds = head,
            outroSeconds = tail,
        )
        runCatching { container.setAlbumOverride(albumKey, next) }
        val effective = resolveEffectiveSkip(albumKey, next)
        val hasOfficial = cachedSkipSegment(albumKey)?.hasAnySkip == true
        teikengstudio.xmpro.player.SmartSkip.setMode(effective.mode)
        teikengstudio.xmpro.player.SmartSkip.setEnabled(effective.enabled && !hasOfficial)
        _state.update { it.copy(albumOverride = next) }
        if (effective.enabled && effective.mode == teikengstudio.xmpro.player.SmartSkip.MODE_SMART && !hasOfficial) {
            viewModelScope.launch {
                val seg = ensureSkipSegment(albumKey)
                applyRecommendedSkipState(albumKey, seg, effective)
            }
        }
    }

    /** Clears per-album skip settings so the album inherits the global configuration. */
    fun clearAlbumSkipOverride() {
        val albumKey = _state.value.playing?.albumKey.orEmpty()
        if (albumKey.isEmpty()) return
        val existing = container.albumOverride(albumKey) ?: return
        val next = existing.withoutSkip()
        runCatching { container.setAlbumOverride(albumKey, next) }
        val effective = resolveEffectiveSkip(albumKey, next.takeIf { !it.isEmpty })
        val hasOfficial = cachedSkipSegment(albumKey)?.hasAnySkip == true
        teikengstudio.xmpro.player.SmartSkip.setMode(effective.mode)
        teikengstudio.xmpro.player.SmartSkip.setEnabled(effective.enabled && !hasOfficial)
        _state.update {
            it.copy(
                albumOverride = next.takeIf { o -> !o.isEmpty },
                message = "已恢复继承全局设置",
            )
        }
    }

    /** Persists the official recommended head/tail skip seconds to the current album override. */
    fun applyRecommendedSkipToAlbum() {
        val current = _state.value
        val albumKey = current.playing?.albumKey.orEmpty()
        val recHead = current.recommendedIntroSeconds ?: 0
        val recTail = current.recommendedOutroSeconds ?: 0
        if (albumKey.isEmpty() || (recHead <= 0 && recTail <= 0)) {
            _state.update { it.copy(message = "当前专辑暂无可用建议") }
            return
        }
        setAlbumSkipTrim(
            enabled = true,
            intro = recHead,
            outro = recTail,
            mode = teikengstudio.xmpro.player.SmartSkip.MODE_MANUAL,
        )
        _state.update { it.copy(message = "已应用到本专辑（片头 ${recHead}s · 片尾 ${recTail}s）") }
    }

    /** Forces a fresh lookup of the official skip recommendation for the playing album. */
    fun refreshSkipRecommendation() {
        val albumKey = _state.value.playing?.albumKey.orEmpty()
        if (albumKey.isEmpty()) return
        skipSegmentCache.remove(albumKey)
        skipSegmentMissing.remove(albumKey)
        _state.update { it.copy(recommendedLoading = true) }
        viewModelScope.launch {
            val fetched = ensureSkipSegment(albumKey, forceRefresh = true)
            applyRecommendedSkipState(albumKey, fetched)
            _state.update {
                it.copy(
                    recommendedLoading = false,
                    message = if (fetched?.hasAnySkip == true) {
                        "已刷新推荐：片头 ${fetched.effectiveHeadMs / 1000}s · 片尾 ${fetched.effectiveTailMs / 1000}s"
                    } else {
                        "当前专辑暂无官方建议"
                    },
                )
            }
        }
    }

    /** Toggles temporary auto-skip opt-out for the currently playing episode only. */
    fun toggleEpisodeSkipDisabled() {
        val playingId = _state.value.playing?.id ?: return
        val nextDisabled = episodeSkipDisabledTrackId != playingId
        episodeSkipDisabledTrackId = if (nextDisabled) playingId else null
        _state.update {
            it.copy(
                episodeSkipDisabled = nextDisabled,
                message = if (nextDisabled) "已关闭本集自动跳过" else "已恢复本集自动跳过",
            )
        }
    }

    /** Exports redacted runtime diagnostics text for sharing. */
    fun exportRuntimeLogs(): String {
        val version = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
        }.getOrDefault("unknown")
        return teikengstudio.xmpro.data.AppLogger.export(version)
    }

    fun setUpdateMirror(mirror: String) {
        runCatching { container.setUpdateMirror(mirror) }
        _state.update { it.copy(updateMirror = mirror, updateResult = null, updateUrl = null) }
    }

    /** Probes the project's GitHub releases for a newer build. */
    /**
     * Looks for a newer release.
     *
     * @param silent automatic check on start-up: no busy indicator, and a
     * failure stays invisible instead of reporting a network problem.
     */
    fun checkUpdate(silent: Boolean = false) {
        if (updateCheckInFlight) return
        updateCheckInFlight = true
        if (!silent) _state.update { it.copy(updateChecking = true, updateResult = null, updateUrl = null) }
        val mirror = _state.value.updateMirror
        val current = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0"
        }.getOrDefault("0")
        viewModelScope.launch {
            val outcome = runCatching {
                withContext(Dispatchers.IO) { teikengstudio.xmpro.updater.Updater.latest(current, mirror) }
            }
            val release = outcome.getOrNull()
            // A network failure must not burn the window, otherwise one bad
            // launch hides every later release for half a day.
            if (outcome.isSuccess) container.setUpdateCheckedAt(System.currentTimeMillis())
            _state.update {
                it.copy(
                    updateChecking = false,
                    updateResult = when {
                        release != null -> {
                            val suffix = if (release.notes.isBlank()) "" else "\n\n" + release.notes
                            "发现新版本 ${release.tag}" + suffix
                        }

                        outcome.isSuccess -> "已是最新版本"
                        // A silent check never reports its own failure.
                        silent -> it.updateResult
                        else -> outcome.exceptionOrNull()?.message ?: "检查失败"
                    },
                    updateUrl = release?.apkUrl ?: release?.pageUrl,
                    updateProgress = -1,
                    updateReady = false,
                    updatePrompt = release != null && release.tag != suppressedUpdateTag,
                    updatePromptTag = release?.tag,
                    updateNotes = release?.notes?.takeIf { it.isNotBlank() },
                )
            }
            pendingRelease = release
            pendingFile = null
            updateCheckInFlight = false
        }
    }

    fun clearUpdateResult() = _state.update {
        it.copy(updateResult = null, updateUrl = null, updateProgress = -1, updateReady = false)
    }

    private var pendingRelease: teikengstudio.xmpro.updater.Updater.Release? = null
    private var pendingFile: java.io.File? = null

    /**
     * Downloads the new APK in-app and verifies its SHA-256 against the release's
     * SHA256SUMS before the installer ever sees it.
     */
    /**
     * Turns the start-up probe on or off.
     *
     * Re-enabling clears the throttle so the next launch checks right away
     * instead of waiting out the previous window.
     */
    fun setAutoCheckUpdate(enabled: Boolean) {
        container.setAutoCheckUpdate(enabled)
        if (enabled) {
            // Switching back on is a request to look now, not in twelve hours.
            container.setUpdateCheckedAt(0L)
            autoCheckUpdateSoon()
        }
        _state.update {
            it.copy(
                autoCheckUpdate = enabled,
                message = if (enabled) "已开启自动检查更新" else "已关闭自动检查更新",
            )
        }
    }

    fun dismissUpdatePrompt() {
        suppressedUpdateTag = _state.value.updatePromptTag
        _state.update { it.copy(updatePrompt = false, updatePromptTag = null) }
    }

    /**
     * Reorders the 听书 chips.
     *
     * The order is persisted immediately: the sheet is a live editor, so there
     * is no separate "save" step the user could close without applying.
     */
    fun setListeningTabOrder(order: List<String>) {
        val normalized = ListeningTabs.normalize(order)
        container.setListeningTabOrder(normalized)
        _state.update { it.copy(listeningTabOrder = normalized) }
    }

    fun downloadUpdate() {
        val release = pendingRelease ?: return
        if (_state.value.updateProgress >= 0) return
        _state.update { it.copy(updateProgress = 0, updateReady = false) }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                teikengstudio.xmpro.updater.Updater.download(
                    context = context,
                    release = release,
                    mirror = container.updateMirror(),
                ) { percent ->
                    _state.update { state ->
                        if (state.updateProgress == percent) state else state.copy(updateProgress = percent)
                    }
                }
            }
            when (outcome) {
                is teikengstudio.xmpro.updater.Updater.Download.Done -> {
                    pendingFile = outcome.file
                    _state.update {
                        it.copy(
                            updateReady = true,
                            updateProgress = 100,
                            updateResult = if (outcome.verified) {
                                "已下载并通过 SHA-256 校验，点「安装」继续。"
                            } else {
                                "已下载，但该版本没有提供校验值，无法确认文件完整。"
                            },
                        )
                    }
                }

                is teikengstudio.xmpro.updater.Updater.Download.Failed -> {
                    _state.update { it.copy(updateProgress = -1, updateResult = outcome.message) }
                }
            }
        }
    }

    /** Hands the verified file to the system installer. */
    fun installUpdate() {
        val file = pendingFile ?: return
        val opened = runCatching {
            teikengstudio.xmpro.updater.Updater.install(context, file)
        }.getOrElse { failure ->
            _state.update { it.copy(updateResult = "无法启动安装：" + (failure.message ?: "未知错误")) }
            return
        }
        if (!opened) {
            _state.update {
                it.copy(updateResult = "请在系统设置里允许 XMPro 安装应用，然后回来再点一次「安装」。")
            }
        }
    }

    fun openLink(url: String) = teikengstudio.xmpro.updater.Updater.open(context, url)

    /**
     * Copies the account's login cookie so it can be pasted into another device.
     *
     * Marked sensitive so the system does not preview the token on screen.
     */
    fun copyCookie(identity: String) {
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.IO) { container.exportCookie(identity) }
                val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                    as android.content.ClipboardManager
                val clip = android.content.ClipData.newPlainText("XMPro 登录信息", text).apply {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                        description.extras = android.os.PersistableBundle().apply {
                            putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true)
                        }
                    }
                }
                clipboard.setPrimaryClip(clip)
                _state.update {
                    it.copy(message = "已复制登录信息，可粘贴到其他设备的 Cookie 导入")
                }
            } catch (error: Exception) {
                _state.update { it.copy(message = describe(error)) }
            }
        }
    }

    /** Applies the volume immediately and remembers it for the next track. */
    fun setVolume(volume: Float) {
        val level = volume.coerceIn(0f, 1f)
        runCatching { container.setPlayVolume(level) }
        playback.setVolume(level)
        _state.update { it.copy(playVolume = level) }
    }

    fun setDynamicColor(enabled: Boolean) {
        runCatching { container.setDynamicColor(enabled) }
        _state.update { it.copy(dynamicColor = enabled) }
    }

    // -------------------------------------------------------------------- user

    /** Opens an anchor homepage; needs no session. */
    fun openUser(uid: String) {
        if (uid.isEmpty()) return
        _state.update { it.copy(userPage = null, userLoading = true, userError = null) }
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    XmlyExperience(container.client(container.activeAccount)).userPage(uid)
                }
            }
            _state.update {
                it.copy(
                    userPage = result.getOrNull(),
                    userLoading = false,
                    userError = result.exceptionOrNull()?.let { error -> describe(error) },
                )
            }
        }
    }

    fun closeUser() {
        _state.update { it.copy(userPage = null, userLoading = false, userError = null) }
    }

    // ------------------------------------------------------------------ social

    /** Opens the 我的 sheet for [kind] and fetches its list. */
    fun openSocial(kind: String) {
        _state.update {
            it.copy(socialKind = kind, socialUsers = emptyList(), socialLoading = kind == "following" || kind == "fans")
        }
        if (kind != "following" && kind != "fans") return
        val uid = _state.value.accounts.firstOrNull { it.active }?.uid
            ?: _state.value.accounts.firstOrNull { it.primary }?.uid
            ?: return
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val experience = XmlyExperience(container.client(container.activeAccount))
                    if (kind == "following") experience.following(uid) else experience.fans(uid)
                }
            }
            _state.update {
                it.copy(
                    socialUsers = result.getOrDefault(emptyList()),
                    socialLoading = false,
                    message = result.exceptionOrNull()?.let { error -> describe(error) },
                )
            }
        }
    }

    fun closeSocial() {
        _state.update { it.copy(socialKind = null, socialUsers = emptyList(), socialLoading = false) }
    }

    // ------------------------------------------------------------------ backup

    fun exportBackup(uri: android.net.Uri, includeCredentials: Boolean) {
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    teikengstudio.xmpro.data.BackupManager(container)
                        .export(context.contentResolver, uri, includeCredentials)
                }
            }
            _state.update {
                it.copy(
                    message = result.fold(
                        onSuccess = { bytes -> "已导出备份（${bytes / 1024} KB）" },
                        onFailure = { error -> "导出失败：${describe(error)}" },
                    ),
                )
            }
        }
    }

    fun importBackup(uri: android.net.Uri) {
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    teikengstudio.xmpro.data.BackupManager(container)
                        .import(context.contentResolver, uri)
                }
            }
            result.onSuccess {
                refreshAccounts()
                refreshBookmarks()
                refreshListening()
            }
            _state.update {
                it.copy(
                    accounts = container.accounts(),
                    message = result.fold(
                        onSuccess = { value -> "已恢复备份（${value.accounts} 个账号）" },
                        onFailure = { error -> "恢复失败：${describe(error)}" },
                    ),
                    seedColor = container.seedColor(),
                    quality = container.playbackQuality(),
                    playVolume = container.playVolume(),
                    effectPreset = container.effectPreset(),
                    effectStrength = container.effectStrength(),
                    volumeBoost = container.volumeBoost(),
            updateMirror = container.updateMirror(),
                    skipTrimEnabled = container.skipTrimEnabled(),
                    skipTrimMode = container.skipTrimMode(),
                    introSkipSeconds = container.introSkipSeconds(),
                    outroSkipSeconds = container.outroSkipSeconds(),
                    danmakuEnabled = container.danmakuEnabled(),
                )
            }
        }
    }

    fun setSeedColor(argb: Int) {
        runCatching { container.setSeedColor(argb) }
        _state.update { it.copy(seedColor = argb) }
    }

    /**
     * Pushes the current position of [sessionTrack] to the cloud history.
     * Called on pause, track change, and from the ticker, so a killed process
     * loses at most one interval of progress.
     */
    /** Fills missing album/cover/duration fields on a resolved track from the catalogue entry. */
    private fun fillTrackMetadata(resolved: Track, fallback: Track): Track {
        if (resolved.albumKey.isNotEmpty() &&
            resolved.album.isNotEmpty() &&
            !resolved.coverUrl.isNullOrEmpty() &&
            resolved.duration > 0.0
        ) {
            return resolved
        }
        return Track(
            rawId = resolved.number.ifEmpty { fallback.number },
            title = resolved.title.ifEmpty { fallback.title },
            artist = resolved.artist.ifEmpty { fallback.artist },
            album = resolved.album.ifEmpty { fallback.album },
            albumId = resolved.albumKey.ifEmpty { fallback.albumKey },
            duration = if (resolved.duration > 0.0) resolved.duration else fallback.duration,
            coverUrl = resolved.coverUrl?.takeIf { it.isNotEmpty() } ?: fallback.coverUrl,
            raw = resolved.raw.ifEmpty { fallback.raw },
        )
    }

    /** Re-reads the locally remembered album positions and refreshes the merged history view. */
    private fun refreshPositions() {
        val grouped = runCatching {
            container.positions()
                .mapNotNull { teikengstudio.xmpro.model.PlayPosition.fromJson(it) }
                .groupBy { it.albumKey }
                .mapValues { (_, rows) -> rows.sortedByDescending { it.at } }
        }.getOrDefault(emptyMap())
        _state.update {
            it.copy(
                albumPositions = grouped,
                history = teikengstudio.xmpro.data.HistoryMerger.merge(cloudHistory, grouped),
            )
        }
    }

    private fun syncProgress() {
        val track = sessionTrack ?: return
        val startedRaw = sessionStartedAt
        if (startedRaw <= 0) return
        val position = playback.currentPosition() / 1000.0
        val endedAt = teikengstudio.xmpro.api.ServerClock.now()
        val started = startedRaw.coerceAtMost(endedAt).coerceAtLeast(1L)
        // Written before the network call so a failed sync still keeps the place
        // reachable from this device and visible in the History tab immediately.
        runCatching { container.rememberPosition(track, position) }
        refreshPositions()
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    XmlyHistory(container.client(sessionIdentity ?: container.activeAccount))
                        .sync(track, position, started, endedAt)
                }
            }.onFailure { error ->
                android.util.Log.w(
                    "XMProHistory",
                    "sync failed track=${track.id} album=${track.albumKey}: ${error.message}",
                )
                // A missing or expired login is the one failure the user can act
                // on; anything else stays silent so playback is never interrupted.
                val code = (error as? XmlyException)?.code
                if (code in setOf("auth_required", "login_required", "login_expired")) {
                    _state.update {
                        it.copy(message = "登录信息已失效，播放进度未同步")
                    }
                }
            }
        }
    }

    /**
     * Where the configured intro trim lands, or 0 when it is off.
     *
     * [trackSeconds] is the catalogue duration, which is known before playback
     * starts; the running player has no duration yet at that point.
     */
    private data class EffectiveSkip(
        val enabled: Boolean,
        val mode: String,
        val introSeconds: Int,
        val outroSeconds: Int,
        val fromAlbum: Boolean,
    )

    private data class IntroSeekPlan(
        val startMs: Long,
        val notice: String?,
        val disableEpisode: Boolean,
    )

    private fun resolveEffectiveSkip(
        albumId: String,
        override: teikengstudio.xmpro.data.AlbumPlaybackOverride? = container.albumOverride(albumId),
    ): EffectiveSkip {
        val current = _state.value
        val hasSkip = override?.hasSkipOverride == true
        return EffectiveSkip(
            enabled = override?.skipEnabled ?: current.skipTrimEnabled,
            mode = override?.skipMode ?: current.skipTrimMode,
            introSeconds = override?.introSeconds ?: current.introSkipSeconds,
            outroSeconds = override?.outroSeconds ?: current.outroSkipSeconds,
            fromAlbum = hasSkip,
        )
    }

    private fun cachedSkipSegment(albumId: String): AlbumSkipSegment? {
        if (albumId.isEmpty()) return null
        val entry = skipSegmentCache[albumId] ?: return null
        if (System.currentTimeMillis() - entry.second > SKIP_SEGMENT_TTL_MS) {
            skipSegmentCache.remove(albumId)
            return null
        }
        return entry.first
    }

    private fun isSkipSegmentMissing(albumId: String): Boolean {
        val at = skipSegmentMissing[albumId] ?: return false
        if (System.currentTimeMillis() - at > SKIP_SEGMENT_TTL_MS) {
            skipSegmentMissing.remove(albumId)
            return false
        }
        return true
    }

    private suspend fun ensureSkipSegment(albumId: String, forceRefresh: Boolean = false): AlbumSkipSegment? {
        if (albumId.isEmpty()) return null
        if (!forceRefresh) {
            cachedSkipSegment(albumId)?.let { return it }
            if (isSkipSegmentMissing(albumId)) return null
        }
        val fetched = runCatching {
            withContext(Dispatchers.IO) {
                container.client(container.activeAccount).skipSegment(albumId)
            }
        }.getOrNull()
        val now = System.currentTimeMillis()
        if (fetched != null && fetched.hasAnySkip) {
            skipSegmentMissing.remove(albumId)
            skipSegmentCache[albumId] = fetched to now
            return fetched
        }
        if (fetched != null) {
            skipSegmentCache.remove(albumId)
            skipSegmentMissing[albumId] = now
        }
        return null
    }

    private fun applyRecommendedSkipState(
        albumId: String,
        segment: AlbumSkipSegment?,
        effective: EffectiveSkip = resolveEffectiveSkip(albumId),
    ) {
        val hasOfficial = segment?.hasAnySkip == true
        if (effective.enabled && effective.mode == teikengstudio.xmpro.player.SmartSkip.MODE_SMART) {
            teikengstudio.xmpro.player.SmartSkip.setEnabled(!hasOfficial)
        }
        _state.update {
            it.copy(
                recommendedAlbumId = albumId,
                recommendedIntroSeconds = if (hasOfficial) (segment!!.effectiveHeadMs / 1000) else null,
                recommendedOutroSeconds = if (hasOfficial) (segment!!.effectiveTailMs / 1000) else null,
            )
        }
    }

    private fun planIntroSeek(
        trackSeconds: Double,
        albumId: String,
        effective: EffectiveSkip,
    ): IntroSeekPlan {
        if (!effective.enabled) return IntroSeekPlan(0L, null, false)
        val seg = cachedSkipSegment(albumId)
        val introMs = when (effective.mode) {
            teikengstudio.xmpro.player.SmartSkip.MODE_MANUAL -> effective.introSeconds * 1000L
            else -> seg?.effectiveHeadMs?.toLong() ?: 0L
        }
        val outroMs = when (effective.mode) {
            teikengstudio.xmpro.player.SmartSkip.MODE_MANUAL -> effective.outroSeconds * 1000L
            else -> seg?.effectiveTailMs?.toLong() ?: 0L
        }
        if (introMs <= 0L && outroMs <= 0L) return IntroSeekPlan(0L, null, false)
        val basis = if (trackSeconds > 1) (trackSeconds * 1000).toLong() else _state.value.durationMs
        if (basis > 0L) {
            if (introMs + outroMs >= basis) {
                return IntroSeekPlan(
                    startMs = 0L,
                    notice = "片头和片尾合计不小于本集时长，已关闭本集自动跳过",
                    disableEpisode = true,
                )
            }
            if (basis < introMs + outroMs + 2000L) {
                return IntroSeekPlan(
                    startMs = 0L,
                    notice = "本集较短，将完整播放",
                    disableEpisode = true,
                )
            }
        }
        if (introMs <= 0L) return IntroSeekPlan(0L, null, false)
        return IntroSeekPlan(
            startMs = introMs,
            notice = "已跳过片头 ${introMs / 1000} 秒",
            disableEpisode = false,
        )
    }

    private fun startTicker() {
        if (ticker?.isActive == true) return
        ticker = viewModelScope.launch {
            var sinceSync = 0
            while (isActive) {
                val position = playback.currentPosition()
                if (position != _position.value) _position.value = position
                val current = _state.value
                if (sleepTimerExpired(current)) return@launch
                val duration = current.durationMs
                val playingId = current.playing?.id
                val albumKey = current.playing?.albumKey.orEmpty()
                val effective = resolveEffectiveSkip(albumKey, current.albumOverride)
                val skipSuppressed = playingId != null &&
                    (playingId == episodeSkipDisabledTrackId || playingId == manualSeekTrackId)
                val outro = if (!effective.enabled || skipSuppressed) {
                    0L
                } else if (effective.mode == teikengstudio.xmpro.player.SmartSkip.MODE_MANUAL) {
                    effective.outroSeconds * 1000L
                } else {
                    cachedSkipSegment(albumKey)?.effectiveTailMs?.toLong() ?: 0L
                }
                val now = System.currentTimeMillis()
                if (
                    outro > 0 &&
                    duration > outro + 2000L &&
                    position >= duration - outro &&
                    !resolvingPlayRequest &&
                    playingId != null &&
                    playingId != outroSkippedTrackId &&
                    now - lastPlayStartedAt >= 1500L &&
                    now - lastAdvanceAt >= 2000L
                ) {
                    // Skip the credits by rolling to the next episode once per track.
                    outroSkippedTrackId = playingId
                    teikengstudio.xmpro.data.AppLogger.record("SKIP", "跳过片尾 ${outro / 1000}s -> 下一集")
                    val (list, base) = activeQueueAndIndex(current)
                    if (base < list.lastIndex) {
                        lastAdvanceAt = now
                        playQueue(list, base + 1)
                    } else {
                        playback.toggle()
                    }
                }
                maybePrefetchNext(current, position, duration)
                val nearOutro = outro > 0 && duration > outro + 2000L && (duration - outro - position) <= 15_000L
                val nearSleep = current.sleepAtMillis != null && (current.sleepAtMillis - now) <= 15_000L
                val tickMs = if (appInForeground || nearOutro || nearSleep) 500L else 5_000L
                sinceSync += tickMs.toInt()
                if (sinceSync >= 60_000) {
                    sinceSync = 0
                    syncProgress()
                    persistSession(position)
                }
                delay(tickMs)
            }
        }
    }

    // ------------------------------------------------- listening / subscriptions

    fun refreshListening() {
        if (!_state.value.signedIn) {
            _state.update { it.copy(subscriptions = emptyList(), updates = emptyList(), history = emptyList(), favorites = emptyList()) }
            return
        }
        // What is already on screen decides how loudly a failure is reported.
        val before = _state.value
        _state.update { it.copy(listeningLoading = true, listeningError = null) }
        viewModelScope.launch {
            val identity = container.activeAccount
            if (identity == null) {
                // Without this the spinner stays up for ever on a half-signed-in state.
                _state.update { it.copy(listeningLoading = false, listeningError = "登录信息已失效") }
                return@launch
            }
            val experience = XmlyExperience(container.client(identity))
            val historyClient = XmlyHistory(container.client(identity))
            // The four sections are independent, so they share one round trip
            // window instead of queueing behind each other.
            val (subscriptions, updates, records, favorites) = coroutineScope {
                val subs = async(Dispatchers.IO) { runCatching { experience.subscriptions(1) } }
                val feed = async(Dispatchers.IO) { runCatching { experience.updates() } }
                val history = async(Dispatchers.IO) { runCatching { historyClient.records() } }
                val favs = async(Dispatchers.IO) { runCatching { experience.favorites(1) } }
                ListeningLoad(subs.await(), feed.await(), history.await(), favs.await())
            }
            // Naming the section makes a failure actionable instead of a bare
            // "首页数据无效" over a screen that mostly loaded.
            // A shelf that already has rows keeps them when only the refresh
            // failed, so the red banner is reserved for a section that would
            // otherwise be empty. The transient service error (ret=-1) was
            // painting a scary bar over perfectly usable cached lists.
            val cached = mapOf(
                "订阅" to before.subscriptions.isNotEmpty(),
                "更新" to before.updates.isNotEmpty(),
                "历史" to before.history.isNotEmpty(),
                "收藏" to before.favorites.isNotEmpty(),
            )
            val failed = listOf(
                "订阅" to subscriptions,
                "更新" to updates,
                "历史" to records,
                "收藏" to favorites,
            ).filter { it.second.isFailure }
            val failure = failed.firstOrNull { cached[it.first] != true }
                ?.let { (label, result) -> "${label}加载失败：${describe(result.exceptionOrNull()!!)}" }
            val kept = if (failure == null && failed.isNotEmpty()) {
                failed.joinToString("、") { it.first } + "刷新失败，显示的是上次结果"
            } else {
                null
            }
            records.getOrNull()?.let { cloudHistory = it }
            _state.update { state ->
                state.copy(
                    subscriptions = subscriptions.getOrNull()?.items ?: state.subscriptions,
                    moreSubscriptions = subscriptions.getOrNull()?.hasMore ?: state.moreSubscriptions,
                    subscriptionPage = if (subscriptions.isSuccess) 1 else state.subscriptionPage,
                    updates = updates.getOrNull()?.items ?: state.updates,
                    moreUpdates = updates.getOrNull()?.hasMore ?: state.moreUpdates,
                    nextTimeline = updates.getOrNull()?.nextTimeline ?: state.nextTimeline,
                    history = teikengstudio.xmpro.data.HistoryMerger.merge(cloudHistory, state.albumPositions),
                    favorites = favorites.getOrNull()?.items ?: state.favorites,
                    moreFavorites = favorites.getOrNull()?.hasMore ?: state.moreFavorites,
                    favoritePage = if (favorites.isSuccess) 1 else state.favoritePage,
                    favoriteIds = favorites.getOrNull()?.items?.map { track -> track.id }?.toSet()
                        ?: state.favoriteIds,
                    listeningLoading = false,
                    listeningError = failure,
                    message = kept ?: state.message,
                )
            }
            fillSubscriptionTotals()
        }
    }

    /**
     * Fills in the episode counts the subscription feed never returns.
     *
     * Each album costs one light detail request, four at a time, and only for
     * albums still missing a count, so the shelf asks once and remembers.
     */
    fun fillSubscriptionTotals() {
        val snapshot = _state.value
        val identity = container.activeAccount ?: return
        val missing = snapshot.subscriptions
            .map { it.album }
            .filter { it.total <= 0 && it.id !in snapshot.subscriptionTotals }
            .map { it.id }
            .distinct()
            .take(MAX_SUBSCRIPTION_TOTALS)
        if (missing.isEmpty()) return
        if (subscriptionTotalsJob?.isActive == true) return
        subscriptionTotalsJob = viewModelScope.launch {
            // Delay briefly and pace sequentially so background episode-count probes
            // never burst /mobile/v1/album/track/v2 and trip server rate-limiting.
            delay(1500L)
            val found = LinkedHashMap<String, Int>()
            withContext(Dispatchers.IO) {
                val client = container.client(identity)
                var consecutiveFailures = 0
                for (id in missing) {
                    val count = runCatching { client.albumTrackCount(id) }.getOrDefault(0)
                    if (count > 0) {
                        found[id] = count
                        consecutiveFailures = 0
                    } else {
                        consecutiveFailures++
                        if (consecutiveFailures >= 2) break
                    }
                    delay(220L)
                }
            }
            if (found.isNotEmpty()) {
                _state.update { it.copy(subscriptionTotals = it.subscriptionTotals + found) }
            }
        }
    }

    fun loadMoreSubscriptions() {
        val current = _state.value
        if (!current.moreSubscriptions || current.listeningLoading) return
        val page = current.subscriptionPage + 1
        viewModelScope.launch {
            runCatching {
                val identity = container.activeAccount ?: throw XmlyException("login_required", "请先登录")
                withContext(Dispatchers.IO) { XmlyExperience(container.client(identity)).subscriptions(page) }
            }.onSuccess { result ->
                _state.update {
                    it.copy(
                        subscriptions = it.subscriptions + result.items.filterNot { item ->
                            it.subscriptions.any { known -> known.album.id == item.album.id }
                        },
                        moreSubscriptions = result.hasMore,
                        subscriptionPage = page,
                    )
                }
            }.onFailure { error -> _state.update { it.copy(message = describe(error)) } }
        }
    }

    fun loadMoreUpdates() {
        val current = _state.value
        val before = current.nextTimeline ?: return
        if (!current.moreUpdates || current.listeningLoading) return
        viewModelScope.launch {
            runCatching {
                val identity = container.activeAccount ?: throw XmlyException("login_required", "请先登录")
                withContext(Dispatchers.IO) { XmlyExperience(container.client(identity)).updates(before = before) }
            }.onSuccess { result ->
                _state.update {
                    it.copy(
                        updates = it.updates + result.items.filterNot { item ->
                            it.updates.any { known -> known.track.id == item.track.id }
                        },
                        moreUpdates = result.hasMore,
                        nextTimeline = result.nextTimeline,
                    )
                }
            }.onFailure { error -> _state.update { it.copy(message = describe(error)) } }
        }
    }

    fun loadMoreFavorites() {
        val current = _state.value
        if (!current.moreFavorites || current.listeningLoading) return
        val page = current.favoritePage + 1
        viewModelScope.launch {
            runCatching {
                val identity = container.activeAccount ?: throw XmlyException("login_required", "请先登录")
                withContext(Dispatchers.IO) { XmlyExperience(container.client(identity)).favorites(page) }
            }.onSuccess { result ->
                _state.update {
                    it.copy(
                        favorites = it.favorites + result.items.filterNot { track ->
                            it.favorites.any { known -> known.id == track.id }
                        },
                        favoriteIds = it.favoriteIds + result.items.map { track -> track.id },
                        moreFavorites = result.hasMore,
                        favoritePage = page,
                    )
                }
            }.onFailure { error -> _state.update { it.copy(message = describe(error)) } }
        }
    }

    fun setFavorite(track: Track, favorite: Boolean) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val identity = container.activeAccount ?: throw XmlyException("login_required", "请先登录")
                    XmlyExperience(container.client(identity)).setFavorite(track, favorite)
                }
                _state.update {
                    it.copy(
                        favorites = if (favorite) it.favorites + track else it.favorites.filterNot { row -> row.id == track.id },
                        favoriteIds = if (favorite) it.favoriteIds + track.id else it.favoriteIds - track.id,
                        message = if (favorite) "已收藏" else "已取消收藏",
                    )
                }
            } catch (error: Exception) {
                _state.update { it.copy(message = describe(error)) }
            }
        }
    }

    fun setSubscribed(albumId: String, subscribed: Boolean) {
        val openPage = _state.value.album?.takeIf { it.album.id == albumId }
        val open = openPage?.album
        val anchorUid = (open?.raw?.get("uid")
            ?: open?.raw?.get("anchorUid")
            ?: openPage?.tracks?.firstOrNull()?.raw?.get("uid"))
            ?.toString()
            ?.substringBefore('.')
            ?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) && it != "0" }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val identity = container.activeAccount ?: throw XmlyException("login_required", "请先登录")
                    XmlyExperience(container.client(identity)).setSubscribed(albumId, subscribed, anchorUid)
                }
                // Subscribing used to leave the list untouched, so the album page
                // kept reading "not subscribed" until the whole app reloaded.
                _state.update { state ->
                    val rows = if (subscribed) {
                        if (state.subscriptions.any { it.album.id == albumId }) {
                            state.subscriptions
                        } else {
                            listOf(
                                SubscriptionItem(
                                    album = open ?: Album(rawId = albumId),
                                    latestTitle = "",
                                    unreadCount = 0,
                                    updatedAt = System.currentTimeMillis(),
                                ),
                            ) + state.subscriptions
                        }
                    } else {
                        state.subscriptions.filterNot { it.album.id == albumId }
                    }
                    state.copy(
                        subscriptions = rows,
                        message = if (subscribed) "已订阅" else "已取消订阅",
                    )
                }
                refreshSubscriptions(if (subscribed) open else null)
            } catch (error: Exception) {
                _state.update { it.copy(message = describe(error)) }
            }
        }
    }

    /**
     * Re-reads the first subscription page so the optimistic row is replaced.
     *
     * [keep] survives the merge: a new subscription can fall outside the first
     * page, and dropping it there would flip the album back to "not subscribed".
     */
    private suspend fun refreshSubscriptions(keep: Album? = null) {
        val identity = container.activeAccount ?: return
        runCatching {
            withContext(Dispatchers.IO) { XmlyExperience(container.client(identity)).subscriptions(1) }
        }.onSuccess { page ->
            val items = if (keep != null && page.items.none { it.album.id == keep.id }) {
                listOf(SubscriptionItem(keep, "", 0, System.currentTimeMillis())) + page.items
            } else {
                page.items
            }
            _state.update {
                it.copy(subscriptions = items, moreSubscriptions = page.hasMore, subscriptionPage = 1)
            }
        }
    }

    // ---------------------------------------------------------------- bookmarks

    fun refreshBookmarks() = _state.update { it.copy(bookmarks = container.bookmarks()) }

    /** Saves the current playback position as a bookmark. */
    fun saveBookmark() {
        val track = _state.value.playing ?: return
        val position = playback.currentPosition()
        runCatching {
            val list = container.addBookmark(track, position)
            _state.update { it.copy(bookmarks = list, message = "已保存书签") }
        }.onFailure { error -> _state.update { it.copy(message = describe(error)) } }
    }

    fun removeBookmark(trackId: String) {
        runCatching {
            val list = container.removeBookmark(trackId)
            _state.update { it.copy(bookmarks = list, message = "已删除书签") }
        }.onFailure { error -> _state.update { it.copy(message = describe(error)) } }
    }

    // ----------------------------------------------------------------- account

    fun signIn(raw: String) {
        viewModelScope.launch {
            try {
                val identity = withContext(Dispatchers.IO) { container.signIn(raw) }
                _state.update {
                    it.copy(
                        signedIn = true,
                        account = identity,
                        accounts = container.accounts(),
                        autoClaim = container.autoClaim(),
                        message = "已导入账号",
                    )
                }
                refreshListening()
                loadHome()
            } catch (error: Exception) {
                _state.update { it.copy(message = describe(error)) }
            }
        }
    }

    fun signOut() {
        val identity = _state.value.account
        container.signOut(identity)
        cloudHistory = emptyList()
        _state.update {
            it.copy(
                signedIn = false,
                account = null,
                accounts = container.accounts(),
                subscriptions = emptyList(),
                updates = emptyList(),
                history = emptyList(),
                albumPositions = emptyMap(),
                favorites = emptyList(),
                message = "已退出账号",
            )
        }
    }

    /** Pulls nickname/avatar for every stored account; silent unless manual. */
    fun syncProfiles(manual: Boolean = false) {
        viewModelScope.launch {
            val accounts = container.accounts()
            var failure: String? = null
            for (account in accounts) {
                runCatching { withContext(Dispatchers.IO) { container.refreshProfile(account.identity) } }
                    .onFailure { failure = it.message }
            }
            val refreshed = container.accounts()
            val named = refreshed.any { it.nickname.isNotEmpty() }
            _state.update {
                it.copy(
                    accounts = refreshed,
                    message = when {
                        !manual -> it.message
                        named -> "已同步账号资料"
                        else -> failure ?: "该账号没有可同步的公开资料"
                    },
                )
            }
        }
    }

    fun renameAccount(identity: String, nickname: String) {
        runCatching { container.renameAccount(identity, nickname) }
            .onSuccess { _state.update { it.copy(accounts = container.accounts(), message = "已更新账号名") } }
            .onFailure { error -> _state.update { it.copy(message = describe(error)) } }
    }

    fun refreshAccounts() {
        val list = container.accounts()
        _state.update {
            it.copy(
                accounts = list,
                autoClaim = container.autoClaim(),
                signedIn = list.isNotEmpty(),
                account = container.activeAccount ?: list.firstOrNull()?.identity,
            )
        }
    }

    fun setPrimaryAccount(identity: String) = accountAction({ container.setPrimaryAccount(identity) }, "已设为主账号")

    /**
     * Switches the account in use and reloads everything that belongs to it.
     *
     * The previous account's lists are cleared first, otherwise its subscriptions
     * and favourites stay on screen until each request happens to come back.
     */
    fun switchAccount(identity: String) {
        if (identity == _state.value.account) return
        viewModelScope.launch {
            _state.update { it.copy(accountBusy = true) }
            try {
                withContext(Dispatchers.IO) { container.switchAccount(identity) }
                cloudHistory = emptyList()
                _state.update {
                    it.copy(
                        signedIn = true,
                        account = identity,
                        accounts = container.accounts(),
                        subscriptions = emptyList(),
                        moreSubscriptions = false,
                        subscriptionPage = 0,
                        updates = emptyList(),
                        moreUpdates = false,
                        nextTimeline = null,
                        history = emptyList(),
                        albumPositions = emptyMap(),
                        favorites = emptyList(),
                        moreFavorites = false,
                        favoritePage = 0,
                        favoriteIds = emptySet(),
                        bookmarks = container.bookmarks(),
                        message = "已切换账号",
                    )
                }
                refreshPositions()
                refreshListening()
                loadHome()
            } catch (error: Exception) {
                _state.update { it.copy(message = describe(error)) }
            } finally {
                _state.update { it.copy(accountBusy = false) }
            }
        }
    }

    fun removeAccount(identity: String) = accountAction({ container.removeAccount(identity) }, "已移除账号") {
        _state.update {
            it.copy(signedIn = container.isSignedIn(container.activeAccount), account = container.activeAccount)
        }
    }

    fun queryQuota(identity: String) = accountAction({
        container.refreshQuota(identity)
    }, "听时已更新")

    fun claimOnce(identity: String) = accountAction({
        container.claimOnce(identity)
    }, "已发送领取请求")

    fun resumeRewards(identity: String) = accountAction({
        container.resumeRewards(identity)
    }, "已恢复自动领取")

    fun setAutoClaim(enabled: Boolean) = accountAction({
        container.setAutoClaim(enabled)
    }, if (enabled) "已开启自动领取" else "已关闭自动领取")

    private fun accountAction(block: () -> Unit, success: String, after: () -> Unit = {}) {
        viewModelScope.launch {
            _state.update { it.copy(accountBusy = true) }
            try {
                withContext(Dispatchers.IO) { block() }
                after()
                _state.update {
                    it.copy(accounts = container.accounts(), autoClaim = container.autoClaim(), message = success)
                }
            } catch (error: Exception) {
                _state.update { it.copy(message = describe(error), accounts = container.accounts()) }
            } finally {
                _state.update { it.copy(accountBusy = false) }
            }
        }
    }

    // ------------------------------------------------------------- sms sign-in

    fun geetestConfig(): Map<String, Any> = login.config()

    /** Sends one SMS off the main thread; [onResult] gets the challenge or an error. */
    fun sendSms(
        mobile: String,
        geetest: Map<String, String>,
        onResult: (challenge: String?, error: String?) -> Unit,
    ) {
        viewModelScope.launch {
            try {
                val challenge = withContext(Dispatchers.IO) { login.sendSms(mobile, geetest) }
                onResult(challenge, null)
            } catch (error: Exception) {
                onResult(null, describe(error))
            }
        }
    }

    /** Verifies the code and commits the account; the dialog shows the result. */
    fun verifySms(
        challengeId: String,
        code: String,
        makePrimary: Boolean,
        onResult: (error: String?) -> Unit,
    ) {
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { login.verifySms(challengeId, code) }
                val identity = withContext(Dispatchers.IO) { container.signIn(result, makePrimary) }
                val credentials = result.credentials
                _state.update {
                    it.copy(
                        signedIn = true,
                        account = identity,
                        accounts = container.accounts(),
                        autoClaim = container.autoClaim(),
                        message = "已登录 " + result.nickname.ifEmpty { "账号 ${credentials.uid}" },
                    )
                }
                refreshListening()
                loadHome()
                syncProfiles()
                onResult(null)
            } catch (error: Exception) {
                onResult(describe(error))
            }
        }
    }

    fun cancelSmsLogin() = login.clear()

    // ---------------------------------------------------------------- settings

    fun themeMode(): String = container.themeMode()

    fun setThemeMode(mode: String) = container.setThemeMode(mode)

    fun oledBlack(): Boolean = container.oledBlack()

    fun setOledBlack(enabled: Boolean) = container.setOledBlack(enabled)

    fun dismissMessage() = _state.update { it.copy(message = null) }

    /** Background claim pass; runs on start and then every few minutes. */
    private suspend fun autoClaimLoop() {
        while (true) {
            if (container.autoClaim()) {
                val identity = container.activeAccount
                if (identity != null) {
                    runCatching { withContext(Dispatchers.IO) { container.refreshRewards(identity) } }
                    _state.update { it.copy(accounts = container.accounts()) }
                }
            }
            delay(5 * 60 * 1000L)
        }
    }

    companion object {
        /** Upper bound on catalogue pages a single queue extension may read. */
        private const val MAX_ALBUM_PAGES = 60
        /** Counts are one request per album, so a shelf refresh fills a page at most. */
        private const val MAX_SUBSCRIPTION_TOTALS = 30
        /** Covers an expired URL plus a couple of dropped sockets. */
        private const val MAX_PLAYBACK_RECOVERIES = 3
        private const val RECOVERY_DELAY_MS = 2_000L

        /** Pages fetched per round when growing the queue. */
        private const val QUEUE_PAGE_FETCH = 3
        /** Prefetched resolved URLs stay valid for 15 minutes before re-resolving. */
        private const val PREFETCH_TTL_MS = 15 * 60 * 1000L
        /** Official skip-segment recommendations stay cached for 30 minutes before refresh. */
        private const val SKIP_SEGMENT_TTL_MS = 30 * 60 * 1000L
    }

    override fun onCleared() {
        cancelPrefetch()
        ticker?.cancel()
        login.clear()
        super.onCleared()
    }

    private fun describe(error: Throwable): String =
        if (error is XmlyException) error.message else (error.message ?: "操作失败")
}
