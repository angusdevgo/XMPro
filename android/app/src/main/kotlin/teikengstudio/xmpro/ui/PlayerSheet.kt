package teikengstudio.xmpro.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Forward30
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt
import teikengstudio.xmpro.model.Track
import teikengstudio.xmpro.ui.theme.ThemedContent

/**
 * Full-screen "now playing" page: artwork, transport controls, speed, sleep
 * timer and the play queue.
 */
@OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
)
@Composable
fun PlayerSheet(
    state: UiState,
    positionMs: StateFlow<Long>,
    onDismiss: () -> Unit,
    onToggle: () -> Unit,
    onStop: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSkip: (Long) -> Unit,
    onSeek: (Long) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onQuality: (String) -> Unit = {},
    onEffect: (String) -> Unit = {},
    onEffectStrength: (Int) -> Unit = {},
    onVolumeBoost: (Int) -> Unit = {},
    onFavorite: () -> Unit,
    onBookmark: () -> Unit,
    isFavorite: Boolean,
    onSleepTimer: (Int?) -> Unit,
    onSleepAtTrackEnd: () -> Unit = {},
    onVolume: (Float) -> Unit = {},
    onSelectQueue: (Int) -> Unit,
    onQueueRange: (Int?, Int?) -> Unit = { _, _ -> },
    onOpenAlbum: (String) -> Unit = {},
    onSkipTrim: (Boolean, Int, Int, String) -> Unit = { _, _, _, _ -> },
    onToggleDanmaku: () -> Unit = {},
    onDownload: (String?) -> Unit = {},
    commentsOpen: Boolean = false,
    commentsScope: String = "track",
    commentsHot: Boolean = true,
    comments: List<teikengstudio.xmpro.model.Comment> = emptyList(),
    commentsLoading: Boolean = false,
    commentsError: String? = null,
    commentsTotal: Int = 0,
    commentsHasMore: Boolean = false,
    onOpenComments: () -> Unit = {},
    onCloseComments: () -> Unit = {},
    onLoadMoreComments: () -> Unit = {},
    onRetryComments: () -> Unit = {},
    onSelectCommentsScope: (String) -> Unit = {},
    onSelectCommentsHot: (Boolean) -> Unit = {},
) {
    val track = state.playing
    var queueOpen by remember { mutableStateOf(false) }
    var timerOpen by remember { mutableStateOf(false) }
    var timerCustom by remember { mutableStateOf(false) }
    var timerCustomText by remember { mutableStateOf("") }
    var trimOpen by remember { mutableStateOf(false) }
    var speedOpen by remember { mutableStateOf(false) }
    var audioSheetTab by remember { mutableStateOf<AudioSheetTab?>(null) }
    var downloadOpen by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableFloatStateOf(-1f) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeQueueIndex = remember(state.playing?.id, state.queue, state.queueIndex) {
        state.playing?.id?.let { id ->
            state.queue.indexOfFirst { it.id == id }
        }?.takeIf { it >= 0 } ?: state.queueIndex
    }
    val savedState = state.downloads.firstOrNull { it.id == track?.id }
    val effectPreset = teikengstudio.xmpro.player.EffectPreset.of(state.effectPreset)
    val effectActive = effectPreset != teikengstudio.xmpro.player.EffectPreset.Off
    val boostActive = state.volumeBoost > 0
    val audioPillActive = effectActive || boostActive
    val qualityBadgeText = qualityShortLabel(state.playingQuality)
        .ifEmpty { qualityShortLabel(state.quality) }
        .ifEmpty { "音质" }
    val surface = MaterialTheme.colorScheme.surface

    BackHandler {
        when {
            queueOpen -> queueOpen = false
            timerOpen -> timerOpen = false
            trimOpen -> trimOpen = false
            speedOpen -> speedOpen = false
            audioSheetTab != null -> audioSheetTab = null
            downloadOpen -> downloadOpen = false
            else -> onDismiss()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(surface),
    ) {
        ArtworkBackdrop(
            coverUrl = track?.coverUrl,
            modifier = Modifier
                .fillMaxWidth()
                .height(380.dp),
            topAlpha = 0.68f,
            midAlpha = 0.92f,
        )
        ThemedContent {
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                val coverSize = minOf(maxHeight - 404.dp, maxWidth - 68.dp).coerceIn(168.dp, 296.dp)
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    // 1. Subtle pull-down indicator + clean top bar.
                    Column(Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 36.dp, height = 4.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)),
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                Icons.Filled.KeyboardArrowDown,
                                contentDescription = "收起",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            val topLabel = track?.album?.takeIf { it.isNotEmpty() } ?: "正在播放"
                            Text(
                                text = topLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val downloadDone = savedState?.state == teikengstudio.xmpro.download.DownloadState.DONE
                        val downloadFailed = savedState?.state == teikengstudio.xmpro.download.DownloadState.FAILED
                        val downloadLabel = when (savedState?.state) {
                            null -> "下载"
                            teikengstudio.xmpro.download.DownloadState.DONE -> "已下载"
                            teikengstudio.xmpro.download.DownloadState.FAILED -> "重试下载"
                            teikengstudio.xmpro.download.DownloadState.PAUSED -> "继续下载"
                            else -> "下载中"
                        }
                        IconButton(
                            onClick = { if (savedState == null) downloadOpen = true else onDownload(null) },
                            enabled = track != null && !downloadDone,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                imageVector = when (savedState?.state) {
                                    null -> Icons.Filled.FileDownload
                                    teikengstudio.xmpro.download.DownloadState.DONE -> Icons.Filled.DownloadDone
                                    teikengstudio.xmpro.download.DownloadState.FAILED -> Icons.Filled.Refresh
                                    else -> Icons.Filled.FileDownload
                                },
                                contentDescription = downloadLabel,
                                tint = when {
                                    track == null -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                    downloadFailed -> MaterialTheme.colorScheme.error
                                    downloadDone -> MaterialTheme.colorScheme.primary
                                    savedState != null -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        }
                    }

                    // 2. Hero artwork: swipe horizontally to switch episodes, 250ms crossfade.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        PlayerArtwork(
                            coverUrl = track?.coverUrl,
                            size = coverSize,
                            isPlaying = state.isPlaying,
                            trackKey = track?.number.orEmpty(),
                            danmakuComments = if (state.danmakuTrackNumber == track?.number) {
                                state.danmakuComments
                            } else {
                                emptyList()
                            },
                            danmakuEnabled = state.danmakuEnabled,
                            onNext = onNext,
                            onPrevious = onPrevious,
                        )
                    }

                    // 3. Lower control deck: metadata + quality chip, actions, seekbar, transport, toolbar.
                    Column(Modifier.fillMaxWidth()) {
                        // Episode metadata (left) + direct Quality picker chip & Favorite button (right).
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AnimatedContent(
                                targetState = track?.title ?: "尚未选择声音",
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                transitionSpec = {
                                    (slideInHorizontally(XmMotion.contentSwap()) { it / 8 } + fadeIn(XmMotion.overlayIn())) togetherWith
                                        (slideOutHorizontally(XmMotion.overlayOut()) { -it / 8 } + fadeOut(XmMotion.overlayOut()))
                                },
                                label = "playerTitleSwap",
                            ) { displayTitle ->
                                Column {
                                    Text(
                                        displayTitle,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Start,
                                    )
                                    val subtitle = listOfNotNull(
                                        track?.album?.takeIf { it.isNotEmpty() },
                                        track?.artist?.takeIf { it.isNotEmpty() },
                                    ).joinToString(" · ")
                                    if (subtitle.isNotEmpty()) {
                                        val albumKey = track?.albumKey?.takeIf { it.isNotEmpty() }
                                        Row(
                                            modifier = Modifier
                                                .padding(top = 4.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .then(
                                                    if (albumKey != null) {
                                                        Modifier.clickable { onOpenAlbum(albumKey) }
                                                    } else {
                                                        Modifier
                                                    },
                                                )
                                                .padding(vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                subtitle,
                                                modifier = Modifier.weight(1f, fill = false),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (albumKey != null) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (albumKey != null) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                    contentDescription = "查看专辑",
                                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Surface(
                                onClick = { audioSheetTab = AudioSheetTab.Quality },
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 9.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    if (state.qualitySwitching) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(12.dp),
                                            strokeWidth = 1.6.dp,
                                        )
                                    }
                                    Text(
                                        text = qualityBadgeText,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                    )
                                    Icon(
                                        Icons.Filled.KeyboardArrowDown,
                                        contentDescription = "选择音质",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.width(2.dp))
                            IconButton(
                                onClick = onFavorite,
                                enabled = track != null,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    imageVector = if (isFavorite) {
                                        Icons.Filled.Favorite
                                    } else {
                                        Icons.Filled.FavoriteBorder
                                    },
                                    contentDescription = if (isFavorite) "取消收藏" else "收藏",
                                    tint = when {
                                        track == null -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                        isFavorite -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(23.dp),
                                )
                            }
                        }

                        // 4 non-duplicated one-tap actions: Skip trim · Danmaku · Comments · Bookmark.
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = { trimOpen = true },
                                enabled = track != null,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    if (state.skipTrimEnabled) Icons.Filled.TaskAlt else Icons.Filled.SkipNext,
                                    contentDescription = "跳过头尾",
                                    tint = if (state.skipTrimEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            IconButton(
                                onClick = onToggleDanmaku,
                                enabled = track != null,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    Icons.Filled.Subtitles,
                                    contentDescription = if (state.danmakuEnabled) "关闭封面弹幕" else "开启封面弹幕",
                                    tint = if (state.danmakuEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            IconButton(
                                onClick = onOpenComments,
                                enabled = track != null,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    Icons.Filled.ChatBubbleOutline,
                                    contentDescription = "查看评论",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(
                                onClick = onBookmark,
                                enabled = track != null,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    Icons.Filled.BookmarkBorder,
                                    contentDescription = "书签",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }

                        // Playback progress slider + tabular timestamps.
                        val total = state.durationMs.coerceAtLeast(0)
                        val livePosition by positionMs.collectAsState()
                        val dragging = dragPosition >= 0f
                        val shown = if (dragging) dragPosition.toLong() else livePosition
                        Slider(
                            value = if (total > 0) (shown.toFloat() / total).coerceIn(0f, 1f) else 0f,
                            onValueChange = { value ->
                                if (total > 0) dragPosition = value * total
                            },
                            onValueChangeFinished = {
                                if (dragPosition >= 0f) {
                                    onSeek(dragPosition.toLong())
                                    dragPosition = -1f
                                }
                            },
                            enabled = total > 0,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                        )
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                formatDuration(shown / 1000.0),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = if (dragging) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (dragging) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            Text(
                                formatDuration(total / 1000.0),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        // Primary transport controls with clean circular play button.
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, bottom = 18.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = { onSkip(-10_000) },
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    Icons.Filled.Replay10,
                                    contentDescription = "后退 10 秒",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            IconButton(
                                onClick = onPrevious,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    Icons.Filled.SkipPrevious,
                                    contentDescription = "上一集",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            val playInteraction = remember { MutableInteractionSource() }
                            val playCorner by animateDpAsState(
                                targetValue = if (state.isPlaying) 18.dp else 31.dp,
                                animationSpec = XmMotion.morph(),
                                label = "playButtonCorner",
                            )
                            FilledIconButton(
                                onClick = onToggle,
                                interactionSource = playInteraction,
                                modifier = Modifier
                                    .size(62.dp)
                                    .expressivePress(playInteraction, pressedScale = 0.91f),
                                shape = RoundedCornerShape(playCorner),
                            ) {
                                Icon(
                                    if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (state.isPlaying) "暂停" else "播放",
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            IconButton(
                                onClick = onNext,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    Icons.Filled.SkipNext,
                                    contentDescription = "下一集",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            IconButton(
                                onClick = { onSkip(30_000) },
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    Icons.Filled.Forward30,
                                    contentDescription = "前进 30 秒",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }

                        // Clean bottom 4-slot toolbar: Queue · Speed · Effect · Sleep timer.
                        val timerActive = state.sleepAtMillis != null || state.sleepAtTrackEnd
                        val speedActive = state.speed != 1f
                        val effectSlotLabel = when {
                            effectActive -> effectPreset.label
                            boostActive -> "+${state.volumeBoost}档"
                            else -> "音效"
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                PlayerDockSlot(
                                    label = "列表",
                                    icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                                    active = false,
                                    onClick = { queueOpen = true },
                                )
                                PlayerDockSlot(
                                    label = speedChipLabel(state.speed),
                                    icon = null,
                                    active = speedActive,
                                    onClick = { speedOpen = true },
                                )
                                PlayerDockSlot(
                                    label = effectSlotLabel,
                                    icon = Icons.Filled.GraphicEq,
                                    active = audioPillActive,
                                    onClick = { audioSheetTab = AudioSheetTab.Effect },
                                )
                                PlayerDockSlot(
                                    label = when {
                                        state.sleepAtTrackEnd -> "播完停"
                                        state.sleepAtMillis != null -> "已定时"
                                        else -> "定时"
                                    },
                                    icon = Icons.Filled.Timer,
                                    active = timerActive,
                                    onClick = { timerOpen = true },
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                }
            }
        }
    }

    if (queueOpen) {
        var rangeOpen by remember { mutableStateOf(false) }
        val activeIndex = activeQueueIndex
        val initialIndex = if (state.queue.isNotEmpty() && activeIndex in state.queue.indices) {
            (activeIndex - 1).coerceAtLeast(0)
        } else {
            0
        }
        val queueListState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
        LaunchedEffect(state.queueFrom, state.queueTo) {
            val target = state.playing?.id?.let { id ->
                state.queue.indexOfFirst { it.id == id }
            }?.takeIf { it >= 0 } ?: 0
            queueListState.scrollToItem((target - 1).coerceAtLeast(0))
        }
        AppBottomSheet(onDismissRequest = { queueOpen = false }, sheetState = sheetState) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (state.queueLoading) "播放列表 · 加载全部集数" else "播放列表",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                Surface(
                    onClick = { rangeOpen = !rangeOpen },
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        if (state.queueFrom != null && state.queueTo != null) {
                            "${state.queueFrom}-${state.queueTo}"
                        } else {
                            "共 ${state.queue.size} 集"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
                TextButton(onClick = onStop) { Text("清空") }
            }
            AnimatedVisibility(visible = rangeOpen) {
                val full = state.queueAll.ifEmpty { state.queue }
                Column(
                    Modifier
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                ) {
                    TierGrid(
                        total = full.size,
                        selectedStart = state.queueFrom,
                        selectedEnd = state.queueTo,
                        onPick = { tier ->
                            onQueueRange(tier.from, tier.to)
                            rangeOpen = false
                        },
                    )
                    TextButton(
                        onClick = {
                            onQueueRange(null, null)
                            rangeOpen = false
                        },
                        modifier = Modifier.padding(top = 4.dp),
                    ) { Text("显示全部") }
                }
            }
            LazyColumn(
                state = queueListState,
                modifier = Modifier.heightIn(max = 460.dp),
            ) {
                itemsIndexed(state.queue) { index, item ->
                    val active = index == activeIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 2.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (active) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    Color.Transparent
                                },
                            )
                            .clickable {
                                onSelectQueue(index)
                                queueOpen = false
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Cover(item.coverUrl, 40)
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(horizontal = 10.dp),
                        ) {
                            Text(
                                item.title.ifEmpty { item.number },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (active) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                            Text(
                                listOfNotNull(
                                    item.album.takeIf { it.isNotEmpty() },
                                    formatDuration(item.duration),
                                ).joinToString(" · "),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        if (active) {
                            NowPlayingWave(isPlaying = state.isPlaying)
                        }
                    }
                    if (!active && index < state.queue.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 72.dp, end = 20.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f),
                        )
                    }
                }
            }
        }
    }

    if (trimOpen) {
        AppBottomSheet(
            onDismissRequest = { trimOpen = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            TrimSheet(
                enabled = state.skipTrimEnabled,
                mode = state.skipTrimMode,
                intro = state.introSkipSeconds,
                outro = state.outroSkipSeconds,
                recommendedIntro = state.recommendedIntroSeconds,
                recommendedOutro = state.recommendedOutroSeconds,
                onChange = { on, head, tail, next -> onSkipTrim(on, head, tail, next) },
            )
        }
    }

    if (speedOpen) {
        SpeedSheet(
            speed = state.speed,
            onChange = onSpeedChange,
            onDismiss = { speedOpen = false },
        )
    }

    if (downloadOpen) {
        DownloadQualitySheet(
            onPick = { quality ->
                downloadOpen = false
                onDownload(quality)
            },
            onDismiss = { downloadOpen = false },
        )
    }

    audioSheetTab?.let { initial ->
        AudioControlSheet(
            initialTab = initial,
            showQualityTab = true,
            selectedQuality = state.quality,
            playingQuality = state.playingQuality,
            availableQualities = state.playingAvailableQualities,
            qualitySwitching = state.qualitySwitching,
            preset = state.effectPreset,
            strength = state.effectStrength,
            volumeBoost = state.volumeBoost,
            onQuality = onQuality,
            onPreset = onEffect,
            onStrength = onEffectStrength,
            onVolumeBoost = onVolumeBoost,
            onDismiss = { audioSheetTab = null },
        )
    }

    if (commentsOpen) {
        CommentsSheet(
            total = commentsTotal,
            comments = comments,
            loading = commentsLoading,
            error = commentsError,
            hasMore = commentsHasMore,
            onLoadMore = onLoadMoreComments,
            onRetry = onRetryComments,
            onDismiss = onCloseComments,
            scope = commentsScope,
            canSwitchScope = !track?.albumKey.isNullOrEmpty(),
            onSelectScope = onSelectCommentsScope,
            hot = commentsHot,
            onSelectHot = onSelectCommentsHot,
        )
    }

    if (timerOpen) {
        val remaining = state.sleepAtMillis?.let { deadline ->
            ((deadline - System.currentTimeMillis()) / 60_000L).coerceAtLeast(1L)
        }
        AppBottomSheet(onDismissRequest = { timerOpen = false }) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .animateContentSize(XmMotion.contentSize),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "定时关闭",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            when {
                                state.sleepAtTrackEnd -> "当前会在本集播完后停止播放"
                                remaining != null -> "还有约 $remaining 分钟停止播放"
                                else -> "到达设定时间后自动停止播放"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    if (state.sleepAtMillis != null || state.sleepAtTrackEnd) {
                        TextButton(
                            onClick = {
                                onSleepTimer(null)
                                timerOpen = false
                            },
                        ) { Text("关闭定时") }
                    }
                }
                Spacer(Modifier.height(8.dp))
                listOf(
                    15 to "15 分钟",
                    30 to "30 分钟",
                    45 to "45 分钟",
                    60 to "60 分钟",
                ).forEach { (minutes, label) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSleepTimer(minutes)
                                timerOpen = false
                            }
                            .padding(vertical = 12.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onSleepAtTrackEnd()
                            timerOpen = false
                        }
                        .padding(vertical = 12.dp, horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "本集播完后",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (state.sleepAtTrackEnd) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (state.sleepAtTrackEnd) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.sleepAtTrackEnd) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { timerCustom = !timerCustom }
                        .padding(vertical = 12.dp, horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("自定义分钟…", style = MaterialTheme.typography.bodyMedium)
                }
                if (timerCustom) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = timerCustomText,
                            onValueChange = { input ->
                                timerCustomText = input.filter(Char::isDigit).take(4)
                            },
                            singleLine = true,
                            placeholder = { Text("输入分钟数") },
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = {
                                val minutes = timerCustomText.toIntOrNull() ?: 0
                                if (minutes > 0) {
                                    onSleepTimer(minutes)
                                    timerCustomText = ""
                                    timerOpen = false
                                }
                            },
                            enabled = (timerCustomText.toIntOrNull() ?: 0) > 0,
                        ) { Text("确定") }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun PlayerArtwork(
    coverUrl: String?,
    size: Dp,
    isPlaying: Boolean,
    trackKey: String = "",
    danmakuComments: List<teikengstudio.xmpro.model.Comment> = emptyList(),
    danmakuEnabled: Boolean = false,
    onNext: () -> Unit = {},
    onPrevious: () -> Unit = {},
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var dragX by remember { mutableFloatStateOf(0f) }
    val visualDrag by animateFloatAsState(
        targetValue = dragX.coerceIn(-72f, 72f),
        animationSpec = XmMotion.defaultSpatial(),
        label = "artworkSwipeX",
    )
    val scale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.93f,
        animationSpec = XmMotion.slowSpatial(),
        label = "artworkScale",
    )
    val elevation by animateDpAsState(
        targetValue = if (isPlaying) 10.dp else 4.dp,
        animationSpec = XmMotion.morph(),
        label = "artworkElevation",
    )
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = visualDrag * 0.45f
            }
            .shadow(elevation = elevation, shape = shape, clip = false)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .border(
                width = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                shape = shape,
            )
            .pointerInput(trackKey) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        when {
                            dragX <= -72f -> {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onNext()
                            }
                            dragX >= 72f -> {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPrevious()
                            }
                        }
                        dragX = 0f
                    },
                    onDragCancel = { dragX = 0f },
                    onHorizontalDrag = { _, dragAmount -> dragX += dragAmount },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(
            targetState = coverUrl,
            animationSpec = XmMotion.contentSwap(),
            label = "stageArtwork",
        ) { url ->
            if (url != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(url)
                        .crossfade(160)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(size * 0.32f),
                    )
                }
            }
        }
        CoverDanmakuOverlay(
            trackKey = trackKey,
            comments = danmakuComments,
            enabled = danmakuEnabled,
            isPlaying = isPlaying,
        )
    }
}

/**
 * Picks the quality for one offline episode.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun DownloadQualitySheet(onPick: (String?) -> Unit, onDismiss: () -> Unit) {
    AppBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            Text(
                "下载音质",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
            Text(
                "只影响这一集；批量下载仍使用播放设置里的音质。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
            )
            Spacer(Modifier.height(6.dp))
            val items = listOf(
                null to "跟随播放设置",
                "m4a_128" to "高清 · AAC 128k",
                "m4a_64" to "标准 · AAC 64k",
                "mp3_64" to "省流 · MP3 64k",
                "mp3_32" to "流畅 · MP3 32k",
            )
            items.forEachIndexed { index, (quality, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(quality) }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (index < items.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    )
                }
            }
        }
    }
}

/** Compact preview used by tests/previews. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun QueueRow(track: Track, active: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 3.dp),
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    track.title.ifEmpty { track.number },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    formatDuration(track.duration),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (active) {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = "正在播放",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** Head/tail trim editor: official Ximalaya recommended skip positions or manual seconds. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun TrimSheet(
    enabled: Boolean,
    mode: String,
    intro: Int,
    outro: Int,
    recommendedIntro: Int?,
    recommendedOutro: Int?,
    onChange: (Boolean, Int, Int, String) -> Unit,
) {
    val smart = mode == teikengstudio.xmpro.player.SmartSkip.MODE_SMART
    val hasRecommended = recommendedIntro != null || recommendedOutro != null
    val recHead = recommendedIntro ?: 0
    val recTail = recommendedOutro ?: 0
    Column(Modifier.padding(horizontal = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "跳过头尾",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            androidx.compose.material3.Switch(
                checked = enabled,
                onCheckedChange = { onChange(it, intro, outro, mode) },
            )
        }
        Text(
            if (smart) {
                "优先按喜马拉雅官方推荐的片头片尾位置自动跳过。"
            } else {
                "按固定秒数跳过每集开头与结尾，片尾到点后自动切下一集。"
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 14.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(3.dp),
        ) {
            listOf(
                teikengstudio.xmpro.player.SmartSkip.MODE_SMART to "智能推荐",
                teikengstudio.xmpro.player.SmartSkip.MODE_MANUAL to "手动",
            ).forEach { (value, label) ->
                val active = mode == value
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                        )
                        .clickable { onChange(enabled, intro, outro, value) }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (active) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
        if (hasRecommended) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "已为你定位该专辑片头片尾",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            "建议位置：片头 ${recHead}s · 片尾 ${recTail}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    if (!smart) {
                        Surface(
                            onClick = { onChange(true, recHead, recTail, mode) },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                        ) {
                            Text(
                                "定位到建议位置",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        } else if (smart) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
            ) {
                Text(
                    "当前专辑暂无官方推荐位置，可切换为「手动」自定义秒数。",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
        if (!smart) {
            TrimSlider(
                title = "片头",
                seconds = intro,
                enabled = enabled,
                onChange = { onChange(enabled, it, outro, mode) },
            )
            TrimSlider(
                title = "片尾",
                seconds = outro,
                enabled = enabled,
                onChange = { onChange(enabled, intro, it, mode) },
            )
        }
        TextButton(
            onClick = { onChange(false, intro, outro, mode) },
            modifier = Modifier.padding(bottom = 12.dp),
        ) {
            Text("关闭跳过头尾")
        }
    }
}

@Composable
private fun TrimSlider(
    title: String,
    seconds: Int,
    enabled: Boolean,
    onChange: (Int) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.weight(1f))
            Text(
                if (seconds == 0) {
                    "不跳过"
                } else {
                    "$seconds 秒"
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = seconds.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = 0f..teikengstudio.xmpro.data.MAX_SKIP_SECONDS.toFloat(),
            enabled = enabled,
        )
    }
}

/** Equal-weight slot inside the bottom player toolbar with 210ms shape & color morph. */
@Composable
private fun androidx.compose.foundation.layout.RowScope.PlayerDockSlot(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    active: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val corner by animateDpAsState(
        targetValue = if (active) 20.dp else 12.dp,
        animationSpec = XmMotion.morph(),
        label = "dockSlotCorner",
    )
    val bg by animateColorAsState(
        targetValue = if (active) scheme.primaryContainer else Color.Transparent,
        animationSpec = XmMotion.morph(),
        label = "dockSlotBg",
    )
    val fg by animateColorAsState(
        targetValue = if (active) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        animationSpec = XmMotion.morph(),
        label = "dockSlotFg",
    )
    Row(
        modifier = Modifier
            .weight(1f)
            .height(40.dp)
            .expressivePress(interaction, pressedScale = 0.94f)
            .clip(RoundedCornerShape(corner))
            .background(bg)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            color = if (active) scheme.onPrimaryContainer else scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** `1.0×`, or `1.25×` when the step is not a half. */
private fun speedChipLabel(value: Float): String {
    val text = if (value * 2f == kotlin.math.round(value * 2f)) "%.1f".format(value) else "%.2f".format(value)
    return "${text}×"
}
