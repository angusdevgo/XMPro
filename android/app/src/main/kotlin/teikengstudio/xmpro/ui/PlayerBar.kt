package teikengstudio.xmpro.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.StateFlow

/**
 * Compact mini-player deck embedded as the upper half of [UnifiedBottomDock].
 * Supports horizontal swipe to switch episodes with smooth 250ms content crossfade
 * and circular playback progress around the play/pause button.
 */
@Composable
fun PlayerBarContent(
    state: UiState,
    positionMs: StateFlow<Long>,
    onToggle: () -> Unit,
    onStop: () -> Unit,
    onOpenPlayer: () -> Unit,
    onNext: () -> Unit = {},
    onPrevious: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val title = state.playingTitle ?: return
    val position by positionMs.collectAsState()
    val progress = if (state.durationMs > 0) {
        (position.toFloat() / state.durationMs).coerceIn(0f, 1f)
    } else {
        0f
    }
    val haptics = LocalHapticFeedback.current
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val visualOffset by animateFloatAsState(
        targetValue = dragOffset.coerceIn(-48f, 48f),
        animationSpec = XmMotion.defaultSpatial(),
        label = "miniDrag",
    )
    val scheme = MaterialTheme.colorScheme
    val toggleInteraction = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .clickable(onClick = onOpenPlayer)
            .pointerInput(state.playing?.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        when {
                            dragOffset <= -64f -> {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onNext()
                            }
                            dragOffset >= 64f -> {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPrevious()
                            }
                        }
                        dragOffset = 0f
                    },
                    onDragCancel = { dragOffset = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        dragOffset += dragAmount
                    },
                )
            }
            .padding(start = 10.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(
            targetState = Triple(state.playing?.id ?: title, state.playing?.coverUrl, title),
            modifier = Modifier
                .weight(1f)
                .graphicsLayer { translationX = visualOffset * 0.45f },
            transitionSpec = {
                (slideInHorizontally(XmMotion.contentSwap()) { it / 6 } + fadeIn(XmMotion.overlayIn())) togetherWith
                    (slideOutHorizontally(XmMotion.overlayOut()) { -it / 6 } + fadeOut(XmMotion.overlayOut()))
            },
            label = "miniTrackSwap",
        ) { (_, coverUrl, trackTitle) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Cover(coverUrl, 38)
                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                ) {
                    Text(
                        trackTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                    )
                    Text(
                        listOfNotNull(
                            state.playing?.album?.takeIf { it.isNotEmpty() },
                            if (state.isPlaying) "正在播放" else "已暂停",
                        ).joinToString(" · "),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 1.dp),
                    )
                }
            }
        }

        // Circular progress ring wrapped around the play/pause toggle.
        Box(
            modifier = Modifier
                .size(38.dp)
                .expressivePress(toggleInteraction, pressedScale = 0.90f)
                .clip(CircleShape)
                .clickable(
                    interactionSource = toggleInteraction,
                    indication = null,
                    onClick = onToggle,
                ),
            contentAlignment = Alignment.Center,
        ) {
            val trackColor = scheme.outlineVariant.copy(alpha = 0.65f)
            val activeColor = scheme.primary
            Canvas(modifier = Modifier.size(31.dp)) {
                val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = stroke,
                )
                if (progress > 0f) {
                    drawArc(
                        color = activeColor,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        style = stroke,
                    )
                }
            }
            Icon(
                if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (state.isPlaying) "暂停" else "播放",
                tint = scheme.onSurface,
                modifier = Modifier.size(18.dp),
            )
        }

        IconButton(onClick = onStop, modifier = Modifier.size(34.dp)) {
            Icon(
                Icons.Filled.Close,
                contentDescription = "停止",
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

/** Standalone mini-player wrapper retained for compatibility. */
@Composable
fun PlayerBar(
    state: UiState,
    positionMs: StateFlow<Long>,
    onToggle: () -> Unit,
    onStop: () -> Unit,
    onOpenPlayer: () -> Unit,
    onNext: () -> Unit = {},
    onPrevious: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (state.playingTitle == null) return
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .dockSurface(radius = 22.dp),
        ) {
            PlayerBarContent(
                state = state,
                positionMs = positionMs,
                onToggle = onToggle,
                onStop = onStop,
                onOpenPlayer = onOpenPlayer,
                onNext = onNext,
                onPrevious = onPrevious,
            )
        }
    }
}
