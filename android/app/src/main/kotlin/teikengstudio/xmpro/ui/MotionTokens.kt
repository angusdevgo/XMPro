package teikengstudio.xmpro.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * Centralized Material 3 Expressive motion tokens:
 * - Spatial springs allow crisp physical responsiveness without rubbery wobble.
 * - Effect springs use critical damping (1.0f) so opacity and color never overshoot.
 * - Layered Bezier timings separate 80ms tactile press, 180/150ms overlays, 210ms shape/color
 *   morphs, 250ms content swaps, 280ms container expansion, and 300/200ms panel slides.
 */
object XmMotion {
    val standard = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
    val decelerate = CubicBezierEasing(0f, 0f, 0.2f, 1f)
    val emphasized = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
    val press = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    fun <T> pressFast() = tween<T>(durationMillis = 80, easing = press)
    fun <T> overlayIn() = tween<T>(durationMillis = 180, easing = decelerate)
    fun <T> overlayOut() = tween<T>(durationMillis = 150, easing = standard)
    fun <T> morph() = tween<T>(durationMillis = 210, easing = emphasized)
    fun <T> contentSwap() = tween<T>(durationMillis = 250, easing = emphasized)
    val contentSize = tween<IntSize>(durationMillis = 280, easing = emphasized)
    fun <T> panelIn() = tween<T>(durationMillis = 300, easing = decelerate)
    fun <T> panelOut() = tween<T>(durationMillis = 200, easing = standard)

    fun <T> fastSpatial() = spring<T>(dampingRatio = 0.65f, stiffness = 800f)
    fun <T> defaultSpatial() = spring<T>(dampingRatio = 0.8f, stiffness = 380f)
    fun <T> slowSpatial() = spring<T>(dampingRatio = 0.85f, stiffness = 240f)
    fun <T> defaultEffects() = spring<T>(dampingRatio = 1.0f, stiffness = 1600f)
}

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

val LocalAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * Dual-speed tactile press feedback: 80ms inward press, 210ms emphasized release,
 * applied purely on the GPU draw layer without triggering recomposition or relayout.
 */
fun Modifier.expressivePress(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = if (pressed) XmMotion.pressFast() else XmMotion.morph(),
        label = "expressivePress",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Shared element modifier for album covers when both [SharedTransitionScope] and
 * [AnimatedVisibilityScope] are present in composition; degrades gracefully to a no-op.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.sharedAlbumCover(albumId: String): Modifier = composed {
    if (albumId.isEmpty()) return@composed this
    val shared = LocalSharedTransitionScope.current
    val animated = LocalAnimatedVisibilityScope.current
    if (shared != null && animated != null) {
        with(shared) {
            sharedElement(
                state = rememberSharedContentState(key = "album-cover-$albumId"),
                animatedVisibilityScope = animated,
                boundsTransform = { _, _ -> XmMotion.defaultSpatial() },
            )
        }
    } else {
        this
    }
}

/**
 * Clean underline tab bar with a short rounded pine-mint indicator bar.
 * Supports both centered fixed tabs (e.g. 精选 | 分类 | 排行, 综合 | 最近更新 | 最多播放)
 * and horizontally scrollable tabs (categories, ranking dimensions, listening tabs).
 */
@Composable
fun UnderlineTabBar(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
    compact: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
    spacing: Dp = if (centered) 28.dp else 20.dp,
    onLongClick: ((Int) -> Unit)? = null,
) {
    if (tabs.isEmpty()) return
    if (centered) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(contentPadding),
            horizontalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, label ->
                UnderlineTabItem(
                    label = label,
                    selected = index == selectedIndex,
                    compact = compact,
                    onClick = { onSelect(index) },
                    onLongClick = onLongClick?.let { cb -> { cb(index) } },
                )
            }
        }
    } else {
        val listState = rememberLazyListState()
        LaunchedEffect(selectedIndex, tabs.size) {
            if (selectedIndex in tabs.indices) {
                val visible = listState.layoutInfo.visibleItemsInfo
                if (visible.none { it.index == selectedIndex }) {
                    listState.animateScrollToItem((selectedIndex - 1).coerceAtLeast(0))
                }
            }
        }
        LazyRow(
            state = listState,
            modifier = modifier.fillMaxWidth(),
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            itemsIndexed(tabs) { index, label ->
                UnderlineTabItem(
                    label = label,
                    selected = index == selectedIndex,
                    compact = compact,
                    onClick = { onSelect(index) },
                    onLongClick = onLongClick?.let { cb -> { cb(index) } },
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun UnderlineTabItem(
    label: String,
    selected: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val textColor by animateColorAsState(
        targetValue = if (selected) scheme.primary else scheme.onSurfaceVariant,
        animationSpec = XmMotion.morph(),
        label = "tabTextColor",
    )
    val indicatorWidth by animateDpAsState(
        targetValue = if (selected) (if (compact) 16.dp else 20.dp) else 0.dp,
        animationSpec = XmMotion.defaultSpatial(),
        label = "tabIndicatorWidth",
    )
    val indicatorColor by animateColorAsState(
        targetValue = if (selected) scheme.primary else Color.Transparent,
        animationSpec = XmMotion.morph(),
        label = "tabIndicatorColor",
    )
    val interactionSource = remember { MutableInteractionSource() }
    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    } else {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
        )
    }
    Column(
        modifier = Modifier
            .expressivePress(interactionSource, pressedScale = 0.94f)
            .clip(RoundedCornerShape(8.dp))
            .then(clickModifier)
            .padding(horizontal = 2.dp, vertical = if (compact) 4.dp else 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = textColor,
            maxLines = 1,
        )
        Spacer(Modifier.height(if (compact) 4.dp else 5.dp))
        Box(
            modifier = Modifier
                .width(indicatorWidth)
                .height(2.8.dp)
                .clip(CircleShape)
                .background(indicatorColor),
        )
    }
}

/**
 * Restrained 3-bar audio wave indicator for the currently playing episode.
 * Runs a 1600ms linear phase cycle only while [isPlaying] is true; pauses cleanly
 * to a resting waveform when paused so idle CPU usage stays zero.
 */
@Composable
fun NowPlayingWave(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val phase = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "nowPlayingWave")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "wavePhase",
        ).value
    } else {
        0f
    }
    Row(
        modifier = modifier.size(width = 16.dp, height = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Bottom,
    ) {
        val offsets = floatArrayOf(0f, 0.35f, 0.7f)
        val idleHeights = floatArrayOf(0.42f, 0.78f, 0.54f)
        for (i in 0..2) {
            val fraction = if (isPlaying) {
                val wave = sin(2.0 * PI * (phase + offsets[i])).toFloat()
                0.30f + 0.70f * ((wave + 1f) * 0.5f)
            } else {
                idleHeights[i]
            }
            Box(
                modifier = Modifier
                    .width(2.6.dp)
                    .height((14.dp * fraction).coerceAtLeast(3.dp))
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}
