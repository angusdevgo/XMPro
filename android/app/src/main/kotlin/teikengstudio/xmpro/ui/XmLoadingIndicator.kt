package teikengstudio.xmpro.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.pullToRefreshIndicator
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val SAMPLE_COUNT = 72
private const val MORPH_STEP_MS = 650L

/**
 * Precomputed polar radial tables for the 7 Material 3 Expressive LoadingIndicator shapes
 * (SoftBurst -> Cookie9Sided -> Pentagon -> Pill -> Sunny -> Cookie4Sided -> Oval).
 * Interpolating radii at matching angles guarantees smooth, allocation-free morphing.
 */
private val ExpressiveShapes: List<FloatArray> by lazy {
    fun buildShape(radiusAt: (Double) -> Double): FloatArray = FloatArray(SAMPLE_COUNT) { i ->
        val theta = (2.0 * PI * i) / SAMPLE_COUNT
        radiusAt(theta).toFloat()
    }
    fun superEllipse(a: Double, b: Double, n: Double): (Double) -> Double = { t ->
        val ca = kotlin.math.abs(cos(t)) / a
        val sb = kotlin.math.abs(sin(t)) / b
        (ca.pow(n) + sb.pow(n)).pow(-1.0 / n)
    }
    listOf(
        // 0: SoftBurst (10-petal flower)
        buildShape { t -> 0.80 + 0.19 * cos(10.0 * t) },
        // 1: Cookie9Sided (9-lobe scalloped cookie)
        buildShape { t -> 0.85 + 0.13 * cos(9.0 * t) },
        // 2: Pentagon (rounded 5-sided polygon)
        buildShape { t -> 0.86 + 0.12 * cos(5.0 * t) },
        // 3: Pill (rounded capsule)
        buildShape(superEllipse(a = 1.0, b = 0.62, n = 3.2)),
        // 4: Sunny (8-lobe sun)
        buildShape { t -> 0.82 + 0.16 * cos(8.0 * t) },
        // 5: Cookie4Sided (4-lobe clover)
        buildShape { t -> 0.82 + 0.17 * cos(4.0 * t) },
        // 6: Oval (soft ellipse)
        buildShape(superEllipse(a = 0.98, b = 0.75, n = 2.1)),
    )
}

private val UnitCos: FloatArray by lazy {
    FloatArray(SAMPLE_COUNT) { i -> cos((2.0 * PI * i) / SAMPLE_COUNT).toFloat() }
}
private val UnitSin: FloatArray by lazy {
    FloatArray(SAMPLE_COUNT) { i -> sin((2.0 * PI * i) / SAMPLE_COUNT).toFloat() }
}

/**
 * Material 3 Expressive morphing & rotating loading indicator (matching myDV's expressive spinner).
 * Smoothly morphs across 7 organic polygons every 650ms with a synchronized quarter-turn spring
 * impulse layered over a gentle continuous rotation.
 */
@Composable
fun XmLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    contained: Boolean = false,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
) {
    var shapeIndex by remember { mutableIntStateOf(0) }
    val morph = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(MORPH_STEP_MS)
            morph.snapTo(0f)
            morph.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.62f, stiffness = 220f),
            )
            shapeIndex = (shapeIndex + 1) % ExpressiveShapes.size
            morph.snapTo(0f)
        }
    }

    val spinTransition = rememberInfiniteTransition(label = "xmLoadingSpin")
    val ambientSpin by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4666, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "xmLoadingAmbientAngle",
    )

    val path = remember { Path() }
    val drawColor = if (contained) MaterialTheme.colorScheme.onSecondaryContainer else color
    val shapePadding = if (contained) size * 0.22f else 0.dp

    Box(
        modifier = modifier
            .size(size)
            .then(
                if (contained) {
                    Modifier
                        .shadow(3.dp, CircleShape, clip = false)
                        .clip(CircleShape)
                        .background(containerColor)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .size(size - shapePadding * 2)
        ) {
            val fromShape = ExpressiveShapes[shapeIndex]
            val toShape = ExpressiveShapes[(shapeIndex + 1) % ExpressiveShapes.size]
            val t = morph.value
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val maxRadius = (minOf(this.size.width, this.size.height) / 2f) * 0.94f
            val rotationDeg = ambientSpin + (shapeIndex * 90f) + (t * 90f)

            path.reset()
            for (i in 0 until SAMPLE_COUNT) {
                val r = (fromShape[i] + (toShape[i] - fromShape[i]) * t) * maxRadius
                val x = cx + UnitCos[i] * r
                val y = cy + UnitSin[i] * r
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()

            rotate(degrees = rotationDeg, pivot = center) {
                drawPath(path = path, color = drawColor)
            }
        }
    }
}

/** Centered compact loading row replacing indeterminate linear bars. */
@Composable
fun XmLoadingBanner(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        XmLoadingIndicator(size = size)
    }
}

/** PullToRefreshBox paired with the contained M3 Expressive morphing loading indicator. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun XmPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    state: PullToRefreshState = rememberPullToRefreshState(),
    content: @Composable BoxScope.() -> Unit,
) {
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier,
        state = state,
        indicator = {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .pullToRefreshIndicator(
                        state = state,
                        isRefreshing = isRefreshing,
                        containerColor = Color.Transparent,
                        elevation = 0.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                val fraction = state.distanceFraction.coerceIn(0f, 1f)
                if (isRefreshing || fraction > 0.05f) {
                    XmLoadingIndicator(
                        size = 40.dp,
                        contained = true,
                    )
                }
            }
        },
        content = content,
    )
}
