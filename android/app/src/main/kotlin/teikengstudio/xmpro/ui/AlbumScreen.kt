package teikengstudio.xmpro.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import teikengstudio.xmpro.model.Track

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AlbumScreen(
    state: UiState,
    bottomInset: Dp,
    onBack: () -> Unit,
    onRetry: () -> Unit = {},
    onPlay: (Track) -> Unit,
    onResume: (Track, Long) -> Unit = { track, _ -> onPlay(track) },
    onSubscribe: (String, Boolean) -> Unit,
    onSelectRange: (Int?, Int?) -> Unit,
    onDownload: (List<Track>) -> Unit = {},
    onOpenComments: (String) -> Unit = {},
    onBarsHidden: (Boolean) -> Unit = {},
) {
    BackHandler(onBack = onBack)

    val page = state.album
    val album = page?.album
    val subscribed = album != null && state.subscriptions.any { it.album.id == album.id }
    var expandIntro by remember { mutableStateOf(false) }
    var rangeSheet by remember { mutableStateOf(false) }
    var confirmAll by remember { mutableStateOf(false) }
    var descending by rememberSaveable(album?.id) { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    ScrollHideEffect(listState, onBarsHidden)
    val downloaded = state.downloadedIds
    val baseWindow = remember(state.album, state.albumRangeStart, state.albumRangeEnd) {
        state.albumTracks()
    }
    val window = remember(baseWindow, descending) {
        if (descending) baseWindow.asReversed() else baseWindow
    }
    val playingIdxInWindow = remember(window, state.playing?.id) {
        val pid = state.playing?.id ?: return@remember -1
        window.indexOfFirst { it.id == pid }
    }
    val collapsedTitle by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 140
        }
    }
    val topBarTitleAlphaState = animateFloatAsState(
        targetValue = if (collapsedTitle || album == null) 1f else 0f,
        animationSpec = if (collapsedTitle) XmMotion.overlayIn() else XmMotion.overlayOut(),
        label = "albumTitleAlpha",
    )

    val heroCover = album?.coverUrl ?: page?.tracks?.firstOrNull()?.coverUrl
    val surfaceColor = MaterialTheme.colorScheme.surface

    Box(
        Modifier
            .fillMaxSize()
            .background(surfaceColor),
    ) {
        ArtworkBackdrop(
            coverUrl = heroCover,
            modifier = Modifier
                .fillMaxWidth()
                .height(330.dp),
            topAlpha = 0.68f,
            midAlpha = 0.92f,
        )
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawRect(surfaceColor.copy(alpha = topBarTitleAlphaState.value * 0.92f))
                    }
                    .statusBarsPadding()
                    .padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    album?.title ?: "专辑详情",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer { alpha = topBarTitleAlphaState.value },
                )
                if (album != null) {
                    TextButton(
                        onClick = { onOpenComments(album.id) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            Icons.Filled.ChatBubbleOutline,
                            contentDescription = "全书评论",
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "书评",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            if (state.albumLoading) {
                XmLoadingBanner()
            }
            state.albumError?.let {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            it,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onRetry) {
                            Text(
                                "重试",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            if (page != null && album != null) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = PaddingValues(top = 4.dp, bottom = bottomInset),
                ) {
                    item(key = "album-hero") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                        ) {
                            Row(verticalAlignment = Alignment.Top) {
                                Cover(
                                    url = album.coverUrl ?: page.tracks.firstOrNull()?.coverUrl,
                                    size = 96,
                                    modifier = Modifier.sharedAlbumCover(album.id),
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 14.dp),
                                ) {
                                    Text(
                                        album.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        listOfNotNull(
                                            album.artist.takeIf { it.isNotEmpty() },
                                            "共 ${page.total.coerceAtLeast(album.total)} 集",
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 6.dp),
                                    )
                                    if (album.intro.isNotEmpty()) {
                                        Text(
                                            album.intro,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = if (expandIntro) 14 else 3,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 8.dp)
                                                .animateContentSize(XmMotion.contentSize)
                                                .clickable { expandIntro = !expandIntro },
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val resume = state.albumResume
                                val resumeLabel = resume?.let { record ->
                                    val ordinal = record.track.orderNo
                                        ?: record.track.episode
                                        ?: teikengstudio.xmpro.model.episodeHint(record.track.title)
                                    if (ordinal != null) "继续播放 第 $ordinal 集" else "继续播放"
                                }
                                val playInteraction = remember { MutableInteractionSource() }
                                Button(
                                    onClick = {
                                        if (resume != null) {
                                            onResume(
                                                resume.track,
                                                (resume.positionSeconds * 1000).toLong(),
                                            )
                                        } else {
                                            page.tracks.firstOrNull()?.let(onPlay)
                                        }
                                    },
                                    interactionSource = playInteraction,
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .expressivePress(playInteraction, pressedScale = 0.96f),
                                ) {
                                    Icon(
                                        Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        resumeLabel ?: "播放第 1 集",
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                OutlinedButton(
                                    onClick = { confirmAll = true },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.FileDownload,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        "下载",
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                    )
                                }
                                if (subscribed) {
                                    OutlinedButton(
                                        onClick = { onSubscribe(album.id, false) },
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            "已订阅",
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                        )
                                    }
                                } else {
                                    FilledTonalButton(
                                        onClick = { onSubscribe(album.id, true) },
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            "订阅",
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                item(key = "episodes-header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "剧集列表",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "共 ${page.total.coerceAtLeast(page.tracks.size)} 集",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.weight(1f))
                        if (playingIdxInWindow >= 0) {
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        listState.animateScrollToItem((playingIdxInWindow + 2).coerceAtLeast(0))
                                    }
                                },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    Icons.Filled.MyLocation,
                                    contentDescription = "定位当前集",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }
                        Surface(
                            onClick = { descending = !descending },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.padding(end = 6.dp),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Filled.SwapVert,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    if (descending) "倒序" else "正序",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        Surface(
                            onClick = { rangeSheet = true },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Row(
                                Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Filled.Tune,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (state.albumRangeStart != null) {
                                        "${state.albumRangeStart}-${state.albumRangeEnd}"
                                    } else {
                                        "选集区间"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                itemsIndexed(window, key = { _, track -> track.id }) { idx, track ->
                    val active = state.playing?.id == track.id
                    val order = track.orderNo ?: (page.tracks.indexOf(track) + 1)
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = if (active) 10.dp else 0.dp)
                                .clip(RoundedCornerShape(if (active) 12.dp else 0.dp))
                                .background(
                                    if (active) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                                    } else {
                                        androidx.compose.ui.graphics.Color.Transparent
                                    },
                                )
                                .clickable { onPlay(track) }
                                .padding(
                                    horizontal = if (active) 8.dp else 18.dp,
                                    vertical = 11.dp,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier.width(34.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (active) {
                                    NowPlayingWave(isPlaying = state.isPlaying)
                                } else {
                                    Text(
                                        "%02d".format(order),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp),
                            ) {
                                Text(
                                    track.title.ifEmpty { track.number },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (active) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    formatDuration(track.duration),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 3.dp),
                                )
                            }
                            val saved = track.id in downloaded
                            val queued = state.downloads.any { it.id == track.id }
                            IconButton(
                                onClick = { if (!queued) onDownload(listOf(track)) },
                                enabled = !queued,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    if (saved) Icons.Filled.DownloadDone else Icons.Filled.FileDownload,
                                    contentDescription = if (saved) "已下载" else "下载本集",
                                    tint = if (saved) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        if (!active && idx < window.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 62.dp, end = 16.dp),
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                            )
                        }
                    }
                }
            }
            if (confirmAll) {
                AppBottomSheet(onDismissRequest = { confirmAll = false }) {
                    val count = window.count { it.id !in downloaded }
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
                        Text(
                            "下载整本",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            if (count == 0) {
                                "这本专辑当前列表里的剧集都已加入下载。"
                            } else {
                                "将把当前列表里的 $count 集加入下载队列，可在「我的 · 下载」查看进度。"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 18.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = { confirmAll = false },
                                shape = CircleShape,
                                modifier = Modifier.weight(1f),
                            ) { Text("取消") }
                            Button(
                                onClick = {
                                    confirmAll = false
                                    onDownload(window.filterNot { it.id in downloaded })
                                },
                                enabled = count > 0,
                                shape = CircleShape,
                                modifier = Modifier.weight(1f),
                            ) { Text("开始下载") }
                        }
                    }
                }
            }

            if (rangeSheet) {
                val total = page.total.coerceAtLeast(page.tracks.size)
                AppBottomSheet(
                    onDismissRequest = { rangeSheet = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                ) {
                    // A long serial has dozens of slices; keep the footer reachable.
                    Column(
                        Modifier
                            .heightIn(max = 560.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                    RangePicker(
                        total = total,
                        currentStart = state.albumRangeStart,
                        currentEnd = state.albumRangeEnd,
                        busy = state.albumRangeBusy,
                        onApply = { start, end ->
                            rangeSheet = false
                            onSelectRange(start, end)
                        },
                    )
                    }
                }
            }
        } else if (!state.albumLoading && state.albumError == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("选择专辑查看内容", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        }
    }
}

/** Episode window picker: type a start/end pair or tap a quick segment. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun RangePicker(
    total: Int,
    currentStart: Int?,
    currentEnd: Int?,
    busy: Boolean,
    onApply: (Int?, Int?) -> Unit,
) {
    var startText by rememberSaveable { mutableStateOf(currentStart?.toString() ?: "") }
    var endText by rememberSaveable { mutableStateOf(currentEnd?.toString() ?: "") }
    val start = startText.trim().toIntOrNull()
    val end = endText.trim().toIntOrNull()
    val invalid = (start != null && end != null && start > end) ||
        (start != null && start > total) ||
        (end != null && end > total)

    Column(Modifier.padding(horizontal = 20.dp)) {
        Text(
            "选集区间",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            "共 $total 集，点一段只看这一段",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        TierGrid(
            total = total,
            selectedStart = currentStart,
            selectedEnd = currentEnd,
            enabled = !busy,
            modifier = Modifier.padding(top = 14.dp),
            onPick = { tier -> onApply(tier.from, tier.to) },
        )
        Text(
            "或手动输入",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 16.dp, bottom = 2.dp),
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = startText,
                onValueChange = { input -> startText = input.filter { it.isDigit() }.take(5) },
                label = { Text("起始集") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            Text("至", color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(
                value = endText,
                onValueChange = { input -> endText = input.filter { it.isDigit() }.take(5) },
                label = { Text("结束集") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
        }
        if (invalid) {
            Text(
                "请填写 1 到 $total 之间的集数，且起始不大于结束",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 6.dp),
            )
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 18.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { onApply(null, null) }) { Text("显示全部") }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = { onApply(start, end) },
                enabled = !busy && !invalid && start != null && end != null,
            ) {
                if (busy) {
                    Text("加载中…")
                } else if (start != null && end != null) {
                    Text("查看 $start-$end 集")
                } else {
                    Text("查看")
                }
            }
        }
    }
}
