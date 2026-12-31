package teikengstudio.xmpro.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.StateFlow

data class FloatingNavItem(
    val title: String,
    val selectedIcon: ImageVector,
    val icon: ImageVector,
)

/**
 * Unified floating dock capsule combining the optional mini-player deck above
 * and the primary navigation deck below inside a single continuous container.
 *
 * On secondary detail pages ([navVisible] == false), the lower navigation row
 * smoothly collapses so only the compact mini-player remains floating.
 */
@Composable
fun UnifiedBottomDock(
    items: List<FloatingNavItem>,
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    navVisible: Boolean,
    playerVisible: Boolean,
    state: UiState,
    positionMs: StateFlow<Long>,
    onToggle: () -> Unit,
    onStop: () -> Unit,
    onOpenPlayer: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val anythingVisible = playerVisible || navVisible
    val scheme = MaterialTheme.colorScheme
    val cornerRadius by animateDpAsState(
        targetValue = if (playerVisible && navVisible) 26.dp else 22.dp,
        animationSpec = XmMotion.morph(),
        label = "dockRadius",
    )

    AnimatedVisibility(
        visible = anythingVisible,
        enter = expandVertically(animationSpec = XmMotion.panelIn(), expandFrom = Alignment.Bottom) +
            fadeIn(XmMotion.overlayIn()),
        exit = shrinkVertically(animationSpec = XmMotion.panelOut(), shrinkTowards = Alignment.Bottom) +
            fadeOut(XmMotion.overlayOut()),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .dockSurface(radius = cornerRadius),
            ) {
                AnimatedVisibility(
                    visible = playerVisible,
                    enter = expandVertically(animationSpec = XmMotion.panelIn(), expandFrom = Alignment.Bottom) +
                        fadeIn(XmMotion.overlayIn()),
                    exit = shrinkVertically(animationSpec = XmMotion.panelOut(), shrinkTowards = Alignment.Bottom) +
                        fadeOut(XmMotion.overlayOut()),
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

                AnimatedVisibility(
                    visible = playerVisible && navVisible,
                    enter = fadeIn(XmMotion.overlayIn()),
                    exit = fadeOut(XmMotion.overlayOut()),
                ) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        thickness = 0.5.dp,
                        color = scheme.outlineVariant.copy(alpha = 0.35f),
                    )
                }

                AnimatedVisibility(
                    visible = navVisible,
                    enter = expandVertically(animationSpec = XmMotion.panelIn(), expandFrom = Alignment.Top) +
                        fadeIn(XmMotion.overlayIn()),
                    exit = shrinkVertically(animationSpec = XmMotion.panelOut(), shrinkTowards = Alignment.Top) +
                        fadeOut(XmMotion.overlayOut()),
                ) {
                    SlidingNavRow(
                        items = items,
                        selectedIndex = selectedIndex,
                        onItemSelected = onItemSelected,
                    )
                }
            }
        }
    }
}

@Composable
private fun SlidingNavRow(
    items: List<FloatingNavItem>,
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
) {
    if (items.isEmpty()) return
    val haptics = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .padding(horizontal = 6.dp, vertical = 5.dp),
    ) {
        val slotWidth = maxWidth / items.size
        val indicatorOffset by animateDpAsState(
            targetValue = slotWidth * selectedIndex.coerceIn(0, items.lastIndex),
            animationSpec = XmMotion.defaultSpatial(),
            label = "navPillOffset",
        )

        // Sliding soft-tinted pill behind the active tab.
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(slotWidth)
                .fillMaxHeight()
                .padding(horizontal = 4.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(scheme.primaryContainer.copy(alpha = 0.58f)),
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, item ->
                val selected = index == selectedIndex
                val interactionSource = remember { MutableInteractionSource() }
                val tint by animateColorAsState(
                    targetValue = if (selected) scheme.primary else scheme.onSurfaceVariant,
                    animationSpec = XmMotion.morph(),
                    label = "navTint",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .expressivePress(interactionSource, pressedScale = 0.94f)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                        ) {
                            if (index != selectedIndex) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onItemSelected(index)
                            }
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
                ) {
                    Icon(
                        imageVector = if (selected) item.selectedIcon else item.icon,
                        contentDescription = item.title,
                        tint = tint,
                        modifier = Modifier.size(21.dp),
                    )
                    Text(
                        text = item.title,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = tint,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Backwards-compatible standalone bar wrapper. */
@Composable
fun FloatingBottomBar(
    items: List<FloatingNavItem>,
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") containerColor: Color? = null,
    @Suppress("UNUSED_PARAMETER") indicatorColor: Color = Color.Unspecified,
    topPadding: Dp = 8.dp,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 16.dp, end = 16.dp, top = topPadding, bottom = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .dockSurface(radius = 22.dp),
        ) {
            SlidingNavRow(
                items = items,
                selectedIndex = selectedIndex,
                onItemSelected = onItemSelected,
            )
        }
    }
}
