package teikengstudio.xmpro.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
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
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import teikengstudio.xmpro.model.Track
import teikengstudio.xmpro.ui.theme.ThemedContent

/**
 * Full-screen "now playing" page: artwork, transport controls, speed, sleep
 * timer and the play queue.
 */
@OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    ExperimentalLayoutApi::class,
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
    onAlbumSpeedChange: (Float?) -> Unit = {},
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
    onRemoveQueueItem: (Int) -> Unit = {},
    onReverseQueue: () -> Unit = {},
    onOpenAlbum: (String) -> Unit = {},
    onSkipTrim: (Boolean, Int, Int, String) -> Unit = { _, _, _, _ -> },
    onAlbumSkipTrim: (Boolean, Int, Int, String) -> Unit = { _, _, _, _ -> },
    onClearAlbumSkipOverride: () -> Unit = {},
    onApplyRecommendedSkipToAlbum: () -> Unit = {},
    onRefreshSkipRecommendation: () -> Unit = {},
    onToggleEpisodeSkipDisabled: () -> Unit = {},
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
    onToggleCommentReplies: (String) -> Unit = {},
    onLoadMoreCommentReplies: (String) -> Unit = {},
    onPostComment: (String, String?) -> Unit = { _, _ -> },
    onDeleteComment: (String) -> Unit = {},
    onOpenManuscript: () -> Unit = {},
    onCloseManuscript: () -> Unit = {},
    onRefreshManuscript: () -> Unit = {},
    onManuscriptOffsetChange: (Long) -> Unit = {},
    onManuscriptCopied: () -> Unit = {},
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
    val stagePagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    val pagerScope = rememberCoroutineScope()
    LaunchedEffect(stagePagerState.currentPage, track?.number) {
        if (stagePagerState.currentPage == 1 && track != null) {
            onOpenManuscript()
        }
    }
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
            stagePagerState.currentPage == 1 -> pagerScope.launch { stagePagerState.animateScrollToPage(0) }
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
                val coverSize = minOf(maxHeight - 416.dp, maxWidth - 68.dp).coerceIn(160.dp, 292.dp)
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    // 1. Pull-down pill + Material 3 tonal icon button top bar.
                    Column(Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 6.dp),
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
                            FilledTonalIconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(40.dp),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                            ) {
                                Icon(
                                    Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "收起",
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                val topLabel = track?.album?.takeIf { it.isNotEmpty() } ?: "正在播放"
                                val topAlbumKey = track?.albumKey?.takeIf { it.isNotEmpty() }
                                Text(
                                    text = topLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .then(
                                            if (topAlbumKey != null) {
                                                Modifier.clickable { onOpenAlbum(topAlbumKey) }
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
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
                            FilledTonalIconButton(
                                onClick = { if (savedState == null) downloadOpen = true else onDownload(null) },
                                enabled = track != null && !downloadDone,
                                modifier = Modifier.size(40.dp),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = when {
                                        downloadFailed -> MaterialTheme.colorScheme.errorContainer
                                        downloadDone || savedState != null -> MaterialTheme.colorScheme.secondaryContainer
                                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    contentColor = when {
                                        downloadFailed -> MaterialTheme.colorScheme.onErrorContainer
                                        downloadDone || savedState != null -> MaterialTheme.colorScheme.onSecondaryContainer
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    disabledContainerColor = if (downloadDone) {
                                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.45f)
                                    },
                                    disabledContentColor = if (downloadDone) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                    },
                                ),
                            ) {
                                Icon(
                                    imageVector = when (savedState?.state) {
                                        null -> Icons.Filled.FileDownload
                                        teikengstudio.xmpro.download.DownloadState.DONE -> Icons.Filled.DownloadDone
                                        teikengstudio.xmpro.download.DownloadState.FAILED -> Icons.Filled.Refresh
                                        else -> Icons.Filled.FileDownload
                                    },
                                    contentDescription = downloadLabel,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    // 2. Hero stage: swipe left on cover to reveal inline AI speech-to-text manuscript.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        HorizontalPager(
                            state = stagePagerState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(coverSize),
                            pageSpacing = 14.dp,
                        ) { page ->
                            if (page == 0) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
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
                                    )
                                }
                            } else {
                                InlineManuscriptPanel(
                                    manuscript = state.manuscript?.takeIf { it.trackId == track?.number },
                                    loading = state.manuscriptLoading,
                                    error = state.manuscriptError,
                                    isPlaying = state.isPlaying,
                                    speed = state.speed,
                                    positionMs = positionMs,
                                    onSeek = onSeek,
                                    onRefresh = onRefreshManuscript,
                                    offsetMs = state.manuscriptOffsetMs,
                                    onOffsetChange = onManuscriptOffsetChange,
                                    onCopied = onManuscriptCopied,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            repeat(2) { index ->
                                val selected = stagePagerState.currentPage == index
                                val dotWidth by animateDpAsState(
                                    targetValue = if (selected) 16.dp else 5.dp,
                                    animationSpec = XmMotion.morph(),
                                    label = "stagePagerDot",
                                )
                                Box(
                                    modifier = Modifier
                                        .size(width = dotWidth, height = 5.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                                            },
                                        )
                                        .clickable {
                                            pagerScope.launch { stagePagerState.animateScrollToPage(index) }
                                        },
                                )
                            }
                        }
                    }

                    // 3. Lower control deck: metadata + MD3 tonal pills, wavy slider, expressive transport, connected toolbar.
                    Column(Modifier.fillMaxWidth()) {
                        // Episode metadata (left) + MD3 Quality pill & morphing Favorite toggle (right).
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
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = androidx.compose.foundation.BorderStroke(
                                    width = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                ),
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    if (state.qualitySwitching) {
                                        XmLoadingIndicator(size = 14.dp)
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
                            Spacer(Modifier.width(6.dp))
                            val favCorner by animateDpAsState(
                                targetValue = if (isFavorite) 13.dp else 20.dp,
                                animationSpec = XmMotion.morph(),
                                label = "favoriteToggleCorner",
                            )
                            FilledTonalIconToggleButton(
                                checked = isFavorite,
                                onCheckedChange = { onFavorite() },
                                enabled = track != null,
                                modifier = Modifier.size(40.dp),
                                shape = RoundedCornerShape(favCorner),
                                colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                            ) {
                                Icon(
                                    imageVector = if (isFavorite) {
                                        Icons.Filled.Favorite
                                    } else {
                                        Icons.Filled.FavoriteBorder
                                    },
                                    contentDescription = if (isFavorite) "取消收藏" else "收藏",
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        // 4 MD3 tonal quick-action pills: Skip trim · Danmaku · Comments · Bookmark.
                        val effectiveSkipActive = (state.albumOverride?.skipEnabled ?: state.skipTrimEnabled) &&
                            !state.episodeSkipDisabled
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PlayerQuickActionPill(
                                label = "跳过",
                                icon = if (effectiveSkipActive) Icons.Filled.TaskAlt else Icons.Filled.SkipNext,
                                active = effectiveSkipActive,
                                enabled = track != null,
                                onClick = { trimOpen = true },
                            )
                            PlayerQuickActionPill(
                                label = "弹幕",
                                icon = Icons.Filled.Subtitles,
                                active = state.danmakuEnabled,
                                enabled = track != null,
                                onClick = onToggleDanmaku,
                            )
                            PlayerQuickActionPill(
                                label = "评论",
                                icon = Icons.Filled.ChatBubbleOutline,
                                active = false,
                                enabled = track != null,
                                onClick = onOpenComments,
                            )
                            PlayerQuickActionPill(
                                label = "书签",
                                icon = Icons.Filled.BookmarkBorder,
                                active = false,
                                enabled = track != null,
                                onClick = onBookmark,
                            )
                        }

                        // Thick MD3 capsule media scrubber + tabular timestamps.
                        val total = state.durationMs.coerceAtLeast(0)
                        val livePosition by positionMs.collectAsState()
                        val dragging = dragPosition >= 0f
                        val shown = if (dragging) dragPosition.toLong() else livePosition
                        val progress = if (total > 0) (shown.toFloat() / total).coerceIn(0f, 1f) else 0f
                        var showRemainingTime by remember { mutableStateOf(false) }
                        CapsuleMediaSlider(
                            value = progress,
                            isPlaying = state.isPlaying,
                            enabled = total > 0,
                            tooltipText = if (dragging && total > 0) {
                                formatPlayerTime(shown, hasTotal = true)
                            } else {
                                null
                            },
                            onValueChange = { value ->
                                if (total > 0) dragPosition = value * total
                            },
                            onValueChangeFinished = {
                                if (dragPosition >= 0f) {
                                    onSeek(dragPosition.toLong())
                                    dragPosition = -1f
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                        )
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                formatPlayerTime(shown, hasTotal = total > 0),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = if (dragging) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (dragging) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            val rightTimeText = if (showRemainingTime && total > 0) {
                                "-${formatPlayerTime((total - shown).coerceAtLeast(0L), hasTotal = true)}"
                            } else {
                                formatPlayerTime(total, hasTotal = total > 0)
                            }
                            Text(
                                rightTimeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(enabled = total > 0) { showRemainingTime = !showRemainingTime }
                                    .padding(horizontal = 2.dp, vertical = 1.dp),
                            )
                        }

                        // MD3 Expressive primary transport controls: tonal Prev/Next + morphing hero Play pill.
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, bottom = 18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val replayInteraction = remember { MutableInteractionSource() }
                            IconButton(
                                onClick = { onSkip(-10_000) },
                                interactionSource = replayInteraction,
                                modifier = Modifier
                                    .size(44.dp)
                                    .expressivePress(replayInteraction, pressedScale = 0.9f),
                            ) {
                                Icon(
                                    Icons.Filled.Replay10,
                                    contentDescription = "后退 10 秒",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            val prevInteraction = remember { MutableInteractionSource() }
                            FilledTonalIconButton(
                                onClick = onPrevious,
                                interactionSource = prevInteraction,
                                modifier = Modifier
                                    .size(52.dp)
                                    .expressivePress(prevInteraction, pressedScale = 0.92f),
                                shape = RoundedCornerShape(18.dp),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                            ) {
                                Icon(
                                    Icons.Filled.SkipPrevious,
                                    contentDescription = "上一集",
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                            val playInteraction = remember { MutableInteractionSource() }
                            val playCorner by animateDpAsState(
                                targetValue = if (state.isPlaying) 18.dp else 31.dp,
                                animationSpec = XmMotion.fastSpatial(),
                                label = "playButtonCorner",
                            )
                            FilledIconButton(
                                onClick = onToggle,
                                interactionSource = playInteraction,
                                modifier = Modifier
                                    .size(width = 76.dp, height = 62.dp)
                                    .expressivePress(playInteraction, pressedScale = 0.91f),
                                shape = RoundedCornerShape(playCorner),
                            ) {
                                Icon(
                                    if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (state.isPlaying) "暂停" else "播放",
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                            val nextInteraction = remember { MutableInteractionSource() }
                            FilledTonalIconButton(
                                onClick = onNext,
                                interactionSource = nextInteraction,
                                modifier = Modifier
                                    .size(52.dp)
                                    .expressivePress(nextInteraction, pressedScale = 0.92f),
                                shape = RoundedCornerShape(18.dp),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                            ) {
                                Icon(
                                    Icons.Filled.SkipNext,
                                    contentDescription = "下一集",
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                            val forwardInteraction = remember { MutableInteractionSource() }
                            IconButton(
                                onClick = { onSkip(30_000) },
                                interactionSource = forwardInteraction,
                                modifier = Modifier
                                    .size(44.dp)
                                    .expressivePress(forwardInteraction, pressedScale = 0.9f),
                            ) {
                                Icon(
                                    Icons.Filled.Forward30,
                                    contentDescription = "前进 30 秒",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }

                        // MD3 Expressive Connected Button Group: Queue · Speed · Effect · Sleep timer.
                        val timerActive = state.sleepAtMillis != null || state.sleepAtTrackEnd
                        val speedActive = state.speed != 1f
                        val effectSlotLabel = when {
                            effectActive -> effectPreset.label
                            boostActive -> "+${state.volumeBoost}档"
                            else -> "音效"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            PlayerConnectedSegment(
                                label = "列表",
                                icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                                active = false,
                                isFirst = true,
                                isLast = false,
                                weight = 0.92f,
                                onClick = { queueOpen = true },
                            )
                            PlayerConnectedSegment(
                                label = speedChipLabel(state.speed),
                                icon = null,
                                active = speedActive,
                                isFirst = false,
                                isLast = false,
                                weight = 0.88f,
                                onClick = { speedOpen = true },
                            )
                            PlayerConnectedSegment(
                                label = effectSlotLabel,
                                icon = Icons.Filled.GraphicEq,
                                active = audioPillActive,
                                isFirst = false,
                                isLast = false,
                                weight = 1.24f,
                                onClick = { audioSheetTab = AudioSheetTab.Effect },
                            )
                            PlayerConnectedSegment(
                                label = when {
                                    state.sleepAtTrackEnd -> "播完停"
                                    state.sleepAtMillis != null -> "已定时"
                                    else -> "定时"
                                },
                                icon = Icons.Filled.Timer,
                                active = timerActive,
                                isFirst = false,
                                isLast = true,
                                weight = 0.96f,
                                onClick = { timerOpen = true },
                            )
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
                if (state.queue.size > 1) {
                    IconButton(onClick = onReverseQueue, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Filled.SwapVert,
                            contentDescription = "倒序排列",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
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
                        IconButton(
                            onClick = { onRemoveQueueItem(index) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "移出列表",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                modifier = Modifier.size(16.dp),
                            )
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
        val hasAlbum = !track?.albumKey.isNullOrEmpty()
        AppBottomSheet(
            onDismissRequest = { trimOpen = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            TrimSheet(
                hasAlbum = hasAlbum,
                globalEnabled = state.skipTrimEnabled,
                globalMode = state.skipTrimMode,
                globalIntro = state.introSkipSeconds,
                globalOutro = state.outroSkipSeconds,
                albumOverride = state.albumOverride,
                episodeSkipDisabled = state.episodeSkipDisabled,
                recommendedIntro = state.recommendedIntroSeconds,
                recommendedOutro = state.recommendedOutroSeconds,
                recommendedLoading = state.recommendedLoading,
                onGlobalChange = { on, head, tail, next -> onSkipTrim(on, head, tail, next) },
                onAlbumChange = { on, head, tail, next -> onAlbumSkipTrim(on, head, tail, next) },
                onClearAlbumOverride = onClearAlbumSkipOverride,
                onApplyRecommendedToAlbum = onApplyRecommendedSkipToAlbum,
                onRefreshRecommendation = onRefreshSkipRecommendation,
                onToggleEpisodeSkipDisabled = onToggleEpisodeSkipDisabled,
            )
        }
    }

    if (speedOpen) {
        SpeedSheet(
            speed = state.speed,
            onChange = onSpeedChange,
            onDismiss = { speedOpen = false },
            canScopeToAlbum = !track?.albumKey.isNullOrEmpty(),
            isAlbumScoped = state.albumOverride?.speed != null,
            onChangeForAlbum = onAlbumSpeedChange,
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
        val myUid = state.accounts.firstOrNull { it.active }?.uid.orEmpty()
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
            repliesMap = state.commentReplies,
            onToggleReplies = onToggleCommentReplies,
            onLoadMoreReplies = onLoadMoreCommentReplies,
            canPost = track != null,
            signedIn = state.signedIn,
            myUid = myUid,
            submitting = state.commentSubmitting,
            onPostComment = onPostComment,
            onDeleteComment = onDeleteComment,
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
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        15 to "15 分钟",
                        30 to "30 分钟",
                        45 to "45 分钟",
                        60 to "60 分钟",
                    ).forEach { (minutes, label) ->
                        FilterChip(
                            selected = remaining != null && remaining in (minutes - 1L)..(minutes + 1L),
                            onClick = {
                                onSleepTimer(minutes)
                                timerOpen = false
                            },
                            label = { Text(label) },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            border = null,
                        )
                    }
                    FilterChip(
                        selected = state.sleepAtTrackEnd,
                        onClick = {
                            onSleepAtTrackEnd()
                            timerOpen = false
                        },
                        label = { Text("本集播完后") },
                        leadingIcon = if (state.sleepAtTrackEnd) {
                            {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            null
                        },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        border = null,
                    )
                    FilterChip(
                        selected = timerCustom,
                        onClick = { timerCustom = !timerCustom },
                        label = { Text("自定义") },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                        border = null,
                    )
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
) {
    val context = LocalContext.current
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
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(elevation = elevation, shape = shape, clip = false)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .border(
                width = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                shape = shape,
            ),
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

/** Head/tail trim editor: per-album or global scope, official recommendation, and episode opt-out. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun TrimSheet(
    hasAlbum: Boolean,
    globalEnabled: Boolean,
    globalMode: String,
    globalIntro: Int,
    globalOutro: Int,
    albumOverride: teikengstudio.xmpro.data.AlbumPlaybackOverride?,
    episodeSkipDisabled: Boolean,
    recommendedIntro: Int?,
    recommendedOutro: Int?,
    recommendedLoading: Boolean,
    onGlobalChange: (Boolean, Int, Int, String) -> Unit,
    onAlbumChange: (Boolean, Int, Int, String) -> Unit,
    onClearAlbumOverride: () -> Unit,
    onApplyRecommendedToAlbum: () -> Unit,
    onRefreshRecommendation: () -> Unit,
    onToggleEpisodeSkipDisabled: () -> Unit,
) {
    val hasAlbumSkip = albumOverride?.hasSkipOverride == true
    var scopeAlbum by remember(hasAlbum, hasAlbumSkip) { mutableStateOf(hasAlbum && hasAlbumSkip) }
    var confirmReplaceOpen by remember { mutableStateOf(false) }

    val enabled = if (scopeAlbum) (albumOverride?.skipEnabled ?: globalEnabled) else globalEnabled
    val mode = if (scopeAlbum) (albumOverride?.skipMode ?: globalMode) else globalMode
    val intro = if (scopeAlbum) (albumOverride?.introSeconds ?: globalIntro) else globalIntro
    val outro = if (scopeAlbum) (albumOverride?.outroSeconds ?: globalOutro) else globalOutro
    val onChange: (Boolean, Int, Int, String) -> Unit = { on, head, tail, next ->
        if (scopeAlbum) onAlbumChange(on, head, tail, next) else onGlobalChange(on, head, tail, next)
    }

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
        if (hasAlbum) {
            val scopes = listOf(true to "本专辑", false to "全局默认")
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
            ) {
                scopes.forEachIndexed { index, (isAlbum, label) ->
                    SegmentedButton(
                        selected = scopeAlbum == isAlbum,
                        onClick = { scopeAlbum = isAlbum },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = scopes.size),
                        label = { Text(label) },
                    )
                }
            }
            if (scopeAlbum) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (hasAlbumSkip) "当前使用本专辑独立设置" else "未单独设置的项目继承全局",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (hasAlbumSkip) {
                        TextButton(onClick = onClearAlbumOverride) {
                            Text("恢复继承全局", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
        Text(
            if (smart) {
                "优先按喜马拉雅官方推荐的片头片尾位置自动跳过。"
            } else {
                "按固定秒数跳过每集开头与结尾，设为 0 则不跳过。"
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        val trimModes = listOf(
            teikengstudio.xmpro.player.SmartSkip.MODE_SMART to "智能推荐",
            teikengstudio.xmpro.player.SmartSkip.MODE_MANUAL to "手动",
        )
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
        ) {
            trimModes.forEachIndexed { index, (value, label) ->
                SegmentedButton(
                    selected = mode == value,
                    onClick = { onChange(enabled, intro, outro, value) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = trimModes.size),
                    label = { Text(label) },
                )
            }
        }
        if (hasRecommended) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "官方推荐值",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            "片头 ${recHead}s · 片尾 ${recTail}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    if (hasAlbum) {
                        IconButton(
                            onClick = onRefreshRecommendation,
                            enabled = !recommendedLoading,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                Icons.Filled.Refresh,
                                contentDescription = "刷新推荐",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Surface(
                            onClick = {
                                if (hasAlbumSkip) {
                                    confirmReplaceOpen = true
                                } else {
                                    scopeAlbum = true
                                    onApplyRecommendedToAlbum()
                                }
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                        ) {
                            Text(
                                "应用到本专辑",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        } else if (hasAlbum) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (recommendedLoading) "正在获取官方建议…" else "当前专辑暂无官方建议，可切换「手动」自定义秒数。",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onRefreshRecommendation,
                        enabled = !recommendedLoading,
                    ) {
                        Text("获取建议", style = MaterialTheme.typography.labelMedium)
                    }
                }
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onToggleEpisodeSkipDisabled) {
                Text(if (episodeSkipDisabled) "恢复本集自动跳过" else "本集不跳过")
            }
            TextButton(onClick = { onChange(false, intro, outro, mode) }) {
                Text("关闭跳过头尾")
            }
        }
    }

    if (confirmReplaceOpen) {
        AlertDialog(
            onDismissRequest = { confirmReplaceOpen = false },
            title = { Text("替换本专辑设置") },
            text = { Text("应用后会替换本专辑当前的片头和片尾设置。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmReplaceOpen = false
                        scopeAlbum = true
                        onApplyRecommendedToAlbum()
                    },
                ) { Text("确认应用") }
            },
            dismissButton = {
                TextButton(onClick = { confirmReplaceOpen = false }) { Text("取消") }
            },
        )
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

/** Material 3 tonal quick-action pill (Skip trim · Danmaku · Comments · Bookmark). */
@Composable
private fun androidx.compose.foundation.layout.RowScope.PlayerQuickActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = when {
            !enabled -> scheme.surfaceContainerHigh.copy(alpha = 0.45f)
            active -> scheme.secondaryContainer
            else -> scheme.surfaceContainerHigh
        },
        animationSpec = XmMotion.morph(),
        label = "quickActionBg",
    )
    val fg by animateColorAsState(
        targetValue = when {
            !enabled -> scheme.onSurfaceVariant.copy(alpha = 0.38f)
            active -> scheme.onSecondaryContainer
            else -> scheme.onSurfaceVariant
        },
        animationSpec = XmMotion.morph(),
        label = "quickActionFg",
    )
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        shape = CircleShape,
        color = bg,
        modifier = Modifier
            .weight(1f)
            .height(36.dp)
            .expressivePress(interaction, pressedScale = 0.94f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                color = if (active) scheme.onSecondaryContainer else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Thick Material 3 capsule media scrubber with a flowing wave while playing.
 * - Resting / paused / dragging: full-pill 10dp -> 15dp tonal capsule filled directly by the
 *   primary progress bar (no thin wire, vertical stick thumb, track gaps, or end stop dot).
 * - Playing (not dragging): the active progress bar morphs into a thick (~8.2dp) rounded
 *   flowing sine wave that seamlessly meets the 10dp tonal remaining track; animation stops
 *   completely when paused or dragging to keep idle power draw at zero.
 */
@Composable
private fun CapsuleMediaSlider(
    value: Float,
    isPlaying: Boolean,
    enabled: Boolean,
    tooltipText: String?,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    var isDragging by remember { mutableStateOf(false) }
    var trackWidthPx by remember { mutableFloatStateOf(0f) }

    val barHeight by animateDpAsState(
        targetValue = if (isDragging) 15.dp else 10.dp,
        animationSpec = XmMotion.fastSpatial(),
        label = "capsuleSliderHeight",
    )
    val trackColor by animateColorAsState(
        targetValue = if (isDragging) {
            scheme.surfaceContainerHighest
        } else {
            scheme.surfaceContainerHighest.copy(alpha = 0.85f)
        },
        animationSpec = XmMotion.morph(),
        label = "capsuleTrackColor",
    )
    val waveActive = isPlaying && !isDragging && enabled
    val waveAmpFactor by animateFloatAsState(
        targetValue = if (waveActive) 1f else 0f,
        animationSpec = tween(durationMillis = 280),
        label = "capsuleWaveAmp",
    )
    val wavePhase = if (waveActive || waveAmpFactor > 0.01f) {
        val transition = rememberInfiniteTransition(label = "capsuleWaveTransition")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "capsuleWavePhase",
        )
        phase
    } else {
        0f
    }
    val wavePath = remember { Path() }
    val activeColor = if (enabled) scheme.primary else scheme.onSurface.copy(alpha = 0.24f)
    val handleTint = scheme.onPrimary.copy(alpha = if (isDragging) 0.72f else 0.42f)
    val clampedValue = value.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .height(36.dp)
            .onSizeChanged { trackWidthPx = it.width.toFloat() }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val width = size.width.coerceAtLeast(1).toFloat()
                    isDragging = true
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onValueChange((down.position.x / width).coerceIn(0f, 1f))
                    var currentX = down.position.x
                    drag(down.id) { change ->
                        change.consume()
                        currentX += change.positionChange().x
                        onValueChange((currentX / width).coerceIn(0f, 1f))
                    }
                    isDragging = false
                    onValueChangeFinished()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp),
        ) {
            val centerY = size.height / 2f
            val barH = barHeight.toPx().coerceAtMost(size.height)
            val radius = barH / 2f
            val corner = CornerRadius(radius, radius)
            val topY = centerY - radius

            val fillWidth = (size.width * clampedValue).coerceIn(0f, size.width)
            val drawnWidth = if (fillWidth > 0.5f) {
                fillWidth.coerceAtLeast(barH.coerceAtMost(size.width))
            } else {
                0f
            }

            // Remaining tonal capsule track: full width when flat, retracts smoothly behind the wave.
            val inactiveStartX = if (drawnWidth > barH * 1.4f) {
                ((drawnWidth - radius).coerceAtLeast(0f)) * waveAmpFactor
            } else {
                0f
            }
            val inactiveWidth = (size.width - inactiveStartX).coerceAtLeast(0f)
            if (inactiveWidth > 0.5f) {
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(inactiveStartX, topY),
                    size = Size(inactiveWidth, barH),
                    cornerRadius = corner,
                )
            }

            // Active progress: thick flowing wave while playing, plump solid capsule otherwise.
            if (drawnWidth > 0.5f) {
                if (waveAmpFactor > 0.01f && drawnWidth > barH * 1.4f) {
                    val strokeW = barH * (1f - 0.18f * waveAmpFactor)
                    val halfStroke = strokeW / 2f
                    val startX = halfStroke
                    val endX = (drawnWidth - radius).coerceAtLeast(startX)
                    val span = (endX - startX).coerceAtLeast(0f)
                    val wavelength = 26.dp.toPx()
                    val step = 2.dp.toPx()
                    val maxAmp = 3.5.dp.toPx() * waveAmpFactor
                    val edgeFade = 12.dp.toPx().coerceAtMost(span * 0.35f)

                    wavePath.reset()
                    if (span > 1f) {
                        var x = startX
                        var first = true
                        while (x <= endX) {
                            val distLeft = x - startX
                            val distRight = endX - x
                            val edgeT = if (edgeFade > 0.5f) {
                                (minOf(distLeft, distRight) / edgeFade).coerceIn(0f, 1f)
                            } else {
                                1f
                            }
                            val envelope = edgeT * edgeT * (3f - 2f * edgeT)
                            val y = centerY + sin(((x - startX) / wavelength) * (2.0 * PI).toFloat() - wavePhase) *
                                maxAmp * envelope
                            if (first) {
                                wavePath.moveTo(x, y)
                                first = false
                            } else {
                                wavePath.lineTo(x, y)
                            }
                            if (x == endX) break
                            x = (x + step).coerceAtMost(endX)
                        }
                        drawPath(
                            path = wavePath,
                            color = activeColor,
                            style = Stroke(
                                width = strokeW,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                    }
                    // Smooth rounded leading cap seamlessly joining the remaining 10dp capsule track.
                    drawCircle(
                        color = activeColor,
                        radius = radius,
                        center = Offset(drawnWidth - radius, centerY),
                    )
                } else {
                    drawRoundRect(
                        color = activeColor,
                        topLeft = Offset(0f, topY),
                        size = Size(drawnWidth, barH),
                        cornerRadius = corner,
                    )

                    // Subtle inset pill grip near the leading edge when progress is wide enough.
                    if (drawnWidth > barH * 1.4f) {
                        val gripW = (2.5.dp.toPx()).coerceAtMost(barH * 0.25f)
                        val gripH = barH * 0.46f
                        val gripX = (drawnWidth - radius * 0.72f - gripW / 2f).coerceAtLeast(radius * 0.5f)
                        drawRoundRect(
                            color = handleTint,
                            topLeft = Offset(gripX, centerY - gripH / 2f),
                            size = Size(gripW, gripH),
                            cornerRadius = CornerRadius(gripW / 2f, gripW / 2f),
                        )
                    }
                }
            }
        }

        // Floating MD3 time preview pill while scrubbing.
        if (tooltipText != null && trackWidthPx > 0f) {
            val pillHalfWidthPx = with(density) { 28.dp.toPx() }
            val thumbCenterX = trackWidthPx * clampedValue
            val clampedOffsetX = (thumbCenterX - pillHalfWidthPx)
                .coerceIn(0f, (trackWidthPx - pillHalfWidthPx * 2f).coerceAtLeast(0f))
            val offsetY = with(density) { (-30).dp.roundToPx() }
            Surface(
                shape = CircleShape,
                color = scheme.inverseSurface,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset(clampedOffsetX.roundToInt(), offsetY) },
            ) {
                Text(
                    text = tooltipText,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.inverseOnSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/** Formats playback timestamps, showing `0:00` instead of `--:--` when track duration is known. */
private fun formatPlayerTime(millis: Long, hasTotal: Boolean): String {
    if (!hasTotal) return "--:--"
    if (millis <= 0L) return "0:00"
    return formatDuration(millis / 1000.0)
}

/**
 * Material 3 Expressive connected button group segment:
 * outer corners stay pill-rounded (`22dp`), inner seams use `6dp` corners, and
 * active segments morph to a full `22dp` pill in `primaryContainer`.
 */
@Composable
private fun androidx.compose.foundation.layout.RowScope.PlayerConnectedSegment(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    active: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
    weight: Float,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val startCorner by animateDpAsState(
        targetValue = if (active || isFirst) 22.dp else 6.dp,
        animationSpec = XmMotion.morph(),
        label = "segmentStartCorner",
    )
    val endCorner by animateDpAsState(
        targetValue = if (active || isLast) 22.dp else 6.dp,
        animationSpec = XmMotion.morph(),
        label = "segmentEndCorner",
    )
    val bg by animateColorAsState(
        targetValue = if (active) scheme.primaryContainer else scheme.surfaceContainerHigh,
        animationSpec = XmMotion.morph(),
        label = "segmentBg",
    )
    val fg by animateColorAsState(
        targetValue = if (active) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        animationSpec = XmMotion.morph(),
        label = "segmentFg",
    )
    val shape = RoundedCornerShape(
        topStart = startCorner,
        bottomStart = startCorner,
        topEnd = endCorner,
        bottomEnd = endCorner,
    )
    Row(
        modifier = Modifier
            .weight(weight)
            .height(44.dp)
            .expressivePress(interaction, pressedScale = 0.94f)
            .clip(shape)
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
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(3.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.5.sp,
                fontFeatureSettings = "tnum",
            ),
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
