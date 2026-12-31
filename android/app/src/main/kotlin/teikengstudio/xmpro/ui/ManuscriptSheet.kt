package teikengstudio.xmpro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import teikengstudio.xmpro.model.Manuscript
import teikengstudio.xmpro.model.ManuscriptSegment

/**
 * Inline AI speech-to-text manuscript panel revealed by swiping left on the player artwork.
 * Supports smooth 80ms-interpolated word-level karaoke highlighting, real-time auto-follow
 * scrolling (pausing only on real user drags), and tap-to-seek.
 */
@Composable
fun InlineManuscriptPanel(
    manuscript: Manuscript?,
    loading: Boolean,
    error: String?,
    isPlaying: Boolean,
    speed: Float,
    positionMs: StateFlow<Long>,
    onSeek: (Long) -> Unit,
    onRefresh: () -> Unit,
    offsetMs: Long = 0L,
    onOffsetChange: (Long) -> Unit = {},
    onCopied: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val livePos by positionMs.collectAsState()
    var smoothPos by remember { mutableLongStateOf(livePos) }
    LaunchedEffect(livePos) {
        smoothPos = livePos
    }
    LaunchedEffect(isPlaying, speed, livePos, manuscript) {
        if (!isPlaying || manuscript?.isTimed != true) return@LaunchedEffect
        val anchorPos = livePos
        val anchorTime = System.currentTimeMillis()
        val rate = speed.coerceIn(0.5f, 3f)
        while (true) {
            delay(80L)
            val elapsed = ((System.currentTimeMillis() - anchorTime) * rate).toLong().coerceAtMost(650L)
            smoothPos = anchorPos + elapsed
        }
    }

    val listState = rememberLazyListState()
    val isUserDragging by listState.interactionSource.collectIsDraggedAsState()
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var autoFollow by remember(manuscript?.trackId) { mutableStateOf(true) }
    var initialSnapped by remember(manuscript?.trackId) { mutableStateOf(false) }
    var showSyncBar by remember { mutableStateOf(false) }

    val effectivePos = (smoothPos + offsetMs).coerceAtLeast(0L)
    val activeIndex = remember(manuscript, effectivePos) {
        if (manuscript?.isTimed == true) manuscript.activeSegmentIndex(effectivePos) else -1
    }

    // Pause auto-scroll ONLY when the user physically drags the list (never on programmatic scroll).
    LaunchedEffect(isUserDragging) {
        if (isUserDragging && autoFollow) {
            autoFollow = false
        }
    }

    // Keep the active paragraph pinned cleanly at the top so long audiobook paragraphs are never clipped.
    LaunchedEffect(manuscript?.trackId, activeIndex, autoFollow) {
        if (!autoFollow || activeIndex < 0 || manuscript?.isTimed != true) return@LaunchedEffect
        if (!initialSnapped) {
            initialSnapped = true
            runCatching { listState.scrollToItem(activeIndex, scrollOffset = 0) }
        } else {
            runCatching { listState.animateScrollToItem(activeIndex, scrollOffset = 0) }
        }
    }

    val shape = RoundedCornerShape(24.dp)
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(shape)
            .background(scheme.surfaceContainerLow.copy(alpha = 0.82f))
            .border(
                width = 0.5.dp,
                color = scheme.outlineVariant.copy(alpha = 0.35f),
                shape = shape,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    "AI 文稿",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                )
                if (manuscript != null && manuscript.isTimed) {
                    Surface(
                        shape = CircleShape,
                        color = if (offsetMs != 0L) scheme.tertiaryContainer else scheme.primaryContainer,
                        modifier = Modifier.clickable { showSyncBar = !showSyncBar },
                    ) {
                        val badge = if (offsetMs == 0L) {
                            "语音转文字"
                        } else {
                            val sec = offsetMs / 1000.0
                            if (sec > 0) "+%.1fs".format(sec) else "%.1fs".format(sec)
                        }
                        Text(
                            badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (offsetMs != 0L) scheme.onTertiaryContainer else scheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
                        )
                    }
                }
            }
            if (manuscript?.isTimed == true) {
                IconButton(
                    onClick = { showSyncBar = !showSyncBar },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        Icons.Filled.Tune,
                        contentDescription = "时间轴校准",
                        tint = if (showSyncBar || offsetMs != 0L) scheme.primary else scheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            if (manuscript?.isTimed == true && !autoFollow && activeIndex >= 0) {
                IconButton(
                    onClick = {
                        autoFollow = true
                        scope.launch {
                            runCatching {
                                listState.animateScrollToItem(activeIndex, scrollOffset = 0)
                            }
                        }
                    },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        Icons.Filled.GpsFixed,
                        contentDescription = "定位到当前句",
                        tint = scheme.primary,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
            if (manuscript != null && !manuscript.isEmpty) {
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(manuscript.fullPlainText()))
                        onCopied()
                    },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        Icons.Filled.ContentCopy,
                        contentDescription = "复制全文",
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            IconButton(
                onClick = onRefresh,
                enabled = !loading,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = "刷新文稿",
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp),
                )
            }
        }

        if (showSyncBar && manuscript?.isTimed == true) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(scheme.surfaceContainerHigh.copy(alpha = 0.85f))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val step: (Long) -> Unit = { delta ->
                    onOffsetChange((offsetMs + delta).coerceIn(-60_000L, 60_000L))
                }
                Text(
                    "-5s",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { step(-5000L) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
                Text(
                    "-1s",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { step(-1000L) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
                val sec = offsetMs / 1000.0
                val label = when {
                    offsetMs == 0L -> "校准 0s"
                    sec > 0 -> "提前 +%.0fs".format(sec)
                    else -> "延后 %.0fs".format(sec)
                }
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onOffsetChange(0L) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
                Text(
                    "+1s",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { step(1000L) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
                Text(
                    "+5s",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { step(5000L) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        when {
            loading && manuscript == null -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    XmLoadingBanner()
                }
            }

            error != null && manuscript == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        "AI 文稿加载失败",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        error,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    TextButton(onClick = onRefresh, modifier = Modifier.padding(top = 4.dp)) {
                        Text("重试")
                    }
                }
            }

            manuscript == null || manuscript.isEmpty -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        Icons.Filled.Subtitles,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        "此声音暂无 AI 语音文稿",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Text(
                        "喜马拉雅官方未为当前声音生成语音转文字",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }

            else -> {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 48.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(
                        manuscript.segments,
                        key = { index, seg -> "${index}_${seg.startMs}" },
                    ) { index, segment ->
                        val isActive = index == activeIndex
                        TimedSegmentRow(
                            segment = segment,
                            isActive = isActive,
                            positionMs = if (isActive) effectivePos else -1L,
                            onClick = {
                                autoFollow = true
                                onSeek((segment.startMs - offsetMs).coerceAtLeast(0L))
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimedSegmentRow(
    segment: ManuscriptSegment,
    isActive: Boolean,
    positionMs: Long,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val bg = if (isActive) scheme.primaryContainer.copy(alpha = 0.58f) else scheme.surface.copy(alpha = 0f)
    val inactiveColor = scheme.onSurfaceVariant.copy(alpha = 0.68f)
    val spokenColor = scheme.primary
    val unspokenColor = scheme.onSurface.copy(alpha = 0.48f)

    val activeWordIdx = remember(segment, isActive, positionMs) {
        if (isActive) segment.activeWordIndex(positionMs) else -1
    }
    val styledText = remember(segment, isActive, activeWordIdx, spokenColor, unspokenColor, inactiveColor) {
        if (!isActive) {
            AnnotatedString(segment.text)
        } else if (segment.words.isEmpty()) {
            buildAnnotatedString {
                withStyle(SpanStyle(color = spokenColor, fontWeight = FontWeight.SemiBold)) {
                    append(segment.text)
                }
            }
        } else {
            buildAnnotatedString {
                for (idx in segment.words.indices) {
                    val piece = segment.words[idx]
                    val spoken = idx <= activeWordIdx
                    val current = idx == activeWordIdx
                    withStyle(
                        SpanStyle(
                            color = if (spoken) spokenColor else unspokenColor,
                            fontWeight = when {
                                current -> FontWeight.Bold
                                spoken -> FontWeight.SemiBold
                                else -> FontWeight.Normal
                            },
                        ),
                    ) {
                        append(piece.word)
                    }
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (isActive) {
            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .width(3.dp)
                    .height(14.dp)
                    .clip(CircleShape)
                    .background(scheme.primary),
            )
        }
        Text(
            text = formatDuration(segment.startMs / 1000.0),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
            color = if (isActive) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.padding(top = 2.dp),
        )
        Text(
            text = styledText,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 14.sp, lineHeight = 22.sp),
            color = if (isActive) scheme.onSurface else inactiveColor,
            modifier = Modifier.weight(1f),
        )
    }
}
