package teikengstudio.xmpro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import teikengstudio.xmpro.model.Manuscript
import teikengstudio.xmpro.model.ManuscriptSegment

/**
 * Native Compose AI manuscript reader with word-level timestamp highlighting,
 * auto-follow scrolling, tap-to-seek, and plain-text fallback.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ManuscriptSheet(
    title: String,
    manuscript: Manuscript?,
    loading: Boolean,
    error: String?,
    positionMs: StateFlow<Long>,
    onSeek: (Long) -> Unit,
    onRefresh: () -> Unit,
    onCopied: () -> Unit,
    onDismiss: () -> Unit,
) {
    val livePos by positionMs.collectAsState()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var autoFollow by remember { mutableStateOf(true) }

    val activeIndex = remember(manuscript, livePos) {
        if (manuscript?.isTimed == true) manuscript.activeSegmentIndex(livePos) else -1
    }

    // Pause auto-scroll if the user manually drags the list.
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress && autoFollow) {
            autoFollow = false
        }
    }

    // Smoothly keep the active sentence near the upper-middle of the sheet.
    LaunchedEffect(activeIndex, autoFollow) {
        if (autoFollow && activeIndex >= 0 && manuscript?.isTimed == true) {
            val target = (activeIndex - 2).coerceAtLeast(0)
            runCatching { listState.animateScrollToItem(target) }
        }
    }

    AppBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 320.dp, max = 580.dp)
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            "文稿",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (manuscript != null) {
                            Surface(
                                shape = CircleShape,
                                color = if (manuscript.isTimed) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                            ) {
                                Text(
                                    if (manuscript.isTimed) "AI 同步文稿" else "原文稿",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (manuscript.isTimed) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    if (title.isNotEmpty()) {
                        Text(
                            title,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                if (manuscript?.isTimed == true && !autoFollow && activeIndex >= 0) {
                    IconButton(
                        onClick = {
                            autoFollow = true
                            scope.launch {
                                runCatching {
                                    listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
                                }
                            }
                        },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            Icons.Filled.GpsFixed,
                            contentDescription = "定位到当前句",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
                if (manuscript != null && !manuscript.isEmpty) {
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(manuscript.fullPlainText()))
                            onCopied()
                        },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            Icons.Filled.ContentCopy,
                            contentDescription = "复制全文",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onRefresh,
                    enabled = !loading,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = "刷新文稿",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }

            when {
                loading && manuscript == null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        XmLoadingBanner()
                    }
                }

                error != null && manuscript == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "文稿加载失败",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            error,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                        TextButton(onClick = onRefresh, modifier = Modifier.padding(top = 6.dp)) {
                            Text("重试")
                        }
                    }
                }

                manuscript == null || manuscript.isEmpty -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            Icons.Filled.Subtitles,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp),
                        )
                        Text(
                            "此声音暂无文稿",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                }

                manuscript.isTimed -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        itemsIndexed(
                            manuscript.segments,
                            key = { index, seg -> "${index}_${seg.startMs}" },
                        ) { index, segment ->
                            val isActive = index == activeIndex
                            TimedSegmentRow(
                                segment = segment,
                                isActive = isActive,
                                positionMs = if (isActive) livePos else -1L,
                                onClick = {
                                    autoFollow = true
                                    onSeek(segment.startMs)
                                },
                            )
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        itemsIndexed(manuscript.paragraphs) { _, para ->
                            Text(
                                text = para,
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 24.sp),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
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
    val bg = if (isActive) scheme.primaryContainer.copy(alpha = 0.42f) else scheme.surface.copy(alpha = 0f)
    val baseColor = if (isActive) scheme.onSurface else scheme.onSurfaceVariant
    val activeWordColor = scheme.primary

    val styledText = remember(segment, isActive, positionMs, baseColor, activeWordColor) {
        if (!isActive || segment.words.isEmpty()) {
            AnnotatedString(segment.text)
        } else {
            buildAnnotatedString {
                for (piece in segment.words) {
                    val spoken = positionMs >= piece.startMs
                    val current = positionMs in piece.startMs..piece.endMs
                    withStyle(
                        SpanStyle(
                            color = when {
                                current -> activeWordColor
                                spoken -> scheme.onSurface
                                else -> scheme.onSurfaceVariant.copy(alpha = 0.72f)
                            },
                            fontWeight = if (current) FontWeight.Bold else FontWeight.Medium,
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
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = formatDuration(segment.startMs / 1000.0),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = if (isActive) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.padding(top = 3.dp),
        )
        Text(
            text = styledText,
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
            fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
            color = baseColor,
            modifier = Modifier.weight(1f),
        )
    }
}
