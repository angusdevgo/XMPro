package teikengstudio.xmpro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import teikengstudio.xmpro.model.Comment

/** One normalized comment ready to float across the cover artwork. */
data class DanmakuEntry(
    val id: String,
    val text: String,
    val highlighted: Boolean = false,
)

/** One live pill currently crossing the artwork on [lane]. */
class ActiveDanmaku(
    val uid: Long,
    val entry: DanmakuEntry,
    val lane: Int,
    var xPx: Float,
    val widthPx: Float,
    val speedPxPerSec: Float,
)

/** Collapses line breaks/extra spaces and trims overly long comments for single-line danmaku. */
fun formatDanmakuText(raw: String, maxChars: Int = 34): String {
    val clean = raw.trim().replace(Regex("\\s+"), " ")
    if (clean.isEmpty()) return ""
    if (clean.length <= maxChars) return clean
    return clean.take(maxChars - 1).trimEnd() + "…"
}

/** Filters and deduplicates episode comments for cover danmaku playback. */
fun buildDanmakuEntries(comments: List<Comment>): List<DanmakuEntry> {
    if (comments.isEmpty()) return emptyList()
    val seen = HashSet<String>()
    val out = ArrayList<DanmakuEntry>(comments.size)
    for (comment in comments) {
        val text = formatDanmakuText(comment.content)
        if (text.isEmpty() || !seen.add(text)) continue
        out += DanmakuEntry(
            id = comment.id.ifEmpty { "${out.size}_${text.hashCode()}" },
            text = text,
            highlighted = comment.likes >= 20,
        )
    }
    return out
}

/**
 * Multi-lane horizontal danmaku scheduler with tail-gap collision avoidance.
 * Pure Kotlin so lane spacing, wrap-around, and pause semantics are unit-testable.
 */
class DanmakuEngine(
    private val laneCount: Int,
    private val containerWidthPx: Float,
    private val minGapPx: Float,
    private val baseSpeedPxPerSec: Float,
) {
    private val _active = ArrayList<ActiveDanmaku>()
    val active: List<ActiveDanmaku> get() = _active

    private var entries: List<DanmakuEntry> = emptyList()
    private var cursor = 0
    private var nextUid = 1L
    private var spawnedTotal = 0
    private var cooldownSec = 0f
    private var preferredLane = 0

    fun reset(newEntries: List<DanmakuEntry>) {
        entries = newEntries
        _active.clear()
        cursor = 0
        spawnedTotal = 0
        cooldownSec = 0f
        preferredLane = 0
    }

    fun step(dtSeconds: Float, measureWidth: (DanmakuEntry) -> Float) {
        if (laneCount <= 0 || containerWidthPx <= 0f) return
        val dt = dtSeconds.coerceIn(0f, 0.05f)

        // Advance active items and prune ones that have fully exited on the left.
        var idx = _active.size - 1
        while (idx >= 0) {
            val item = _active[idx]
            item.xPx -= item.speedPxPerSec * dt
            if (item.xPx + item.widthPx < -16f) {
                _active.removeAt(idx)
            }
            idx--
        }

        if (entries.isEmpty()) return
        cooldownSec = (cooldownSec - dt).coerceAtLeast(0f)
        if (cooldownSec > 0f) return

        val entry = entries[cursor]
        val width = measureWidth(entry).coerceAtLeast(32f)
        val lane = pickAvailableLane(width) ?: return
        val speed = speedFor(lane, width)

        _active.add(
            ActiveDanmaku(
                uid = nextUid++,
                entry = entry,
                lane = lane,
                xPx = containerWidthPx + 8f,
                widthPx = width,
                speedPxPerSec = speed,
            ),
        )
        cursor = (cursor + 1) % entries.size
        preferredLane = (lane + 1) % laneCount
        spawnedTotal++
        cooldownSec = if (spawnedTotal <= 2) 0.48f else 0.92f
    }

    private fun speedFor(lane: Int, widthPx: Float): Float {
        // Gentle per-lane & length variation so pills feel organic without crowding.
        val laneFactor = when (lane % 4) {
            0 -> 1.0f
            1 -> 1.08f
            2 -> 0.94f
            else -> 1.04f
        }
        val lengthBoost = (widthPx / containerWidthPx).coerceIn(0f, 1.5f) * 0.12f
        return baseSpeedPxPerSec * (laneFactor + lengthBoost)
    }

    private fun pickAvailableLane(newWidthPx: Float): Int? {
        for (offset in 0 until laneCount) {
            val lane = (preferredLane + offset) % laneCount
            if (isLaneClear(lane, newWidthPx)) return lane
        }
        return null
    }

    private fun isLaneClear(lane: Int, newWidthPx: Float): Boolean {
        val last = _active.lastOrNull { it.lane == lane } ?: return true
        val tailX = last.xPx + last.widthPx
        if (tailX > containerWidthPx - minGapPx) return false
        val newSpeed = speedFor(lane, newWidthPx)
        if (newSpeed <= last.speedPxPerSec) return true
        // Ensure the faster newcomer will not overtake the preceding item before it exits.
        val timeForLastToExit = (tailX + 16f).coerceAtLeast(0f) / last.speedPxPerSec
        val newHeadAtExit = (containerWidthPx + 8f) - newSpeed * timeForLastToExit
        return newHeadAtExit >= minGapPx * 0.5f
    }
}

/**
 * Floating episode-comment danmaku overlay clipped inside the player cover artwork.
 */
@Composable
fun CoverDanmakuOverlay(
    trackKey: String,
    comments: List<Comment>,
    enabled: Boolean,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val entries = remember(trackKey, comments) { buildDanmakuEntries(comments) }
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val textStyle = remember {
        TextStyle(
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 15.sp,
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val laneCount = if (maxHeight >= 220.dp) 4 else 3
        val minGapPx = with(density) { 26.dp.toPx() }
        val baseSpeedPx = with(density) { 54.dp.toPx() }
        val pillHorizontalPadPx = with(density) { 20.dp.toPx() }
        val highlightDotPadPx = with(density) { 10.dp.toPx() }

        val engine = remember(laneCount, widthPx) {
            DanmakuEngine(
                laneCount = laneCount,
                containerWidthPx = widthPx,
                minGapPx = minGapPx,
                baseSpeedPxPerSec = baseSpeedPx,
            )
        }
        val widthCache = remember(trackKey, entries) { HashMap<String, Float>() }
        var frameTick by remember { mutableLongStateOf(0L) }

        LaunchedEffect(trackKey, entries, enabled, engine) {
            if (enabled && entries.isNotEmpty()) {
                engine.reset(entries)
                // Seed the first pill immediately so opening the player feels responsive.
                engine.step(0f) { entry ->
                    widthCache.getOrPut(entry.id) {
                        val measured = textMeasurer.measure(
                            text = entry.text,
                            style = textStyle,
                            maxLines = 1,
                        ).size.width.toFloat()
                        measured + pillHorizontalPadPx + if (entry.highlighted) highlightDotPadPx else 0f
                    }
                }
            } else {
                engine.reset(emptyList())
            }
            frameTick++
        }

        LaunchedEffect(trackKey, entries, enabled, isPlaying, engine) {
            if (!enabled || !isPlaying || entries.isEmpty()) return@LaunchedEffect
            var lastNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        val dt = (frameNanos - lastNanos) / 1_000_000_000f
                        engine.step(dt) { entry ->
                            widthCache.getOrPut(entry.id) {
                                val measured = textMeasurer.measure(
                                    text = entry.text,
                                    style = textStyle,
                                    maxLines = 1,
                                ).size.width.toFloat()
                                measured + pillHorizontalPadPx + if (entry.highlighted) highlightDotPadPx else 0f
                            }
                        }
                        frameTick = frameNanos
                    }
                    lastNanos = frameNanos
                }
            }
        }

        if (enabled && entries.isNotEmpty()) {
            // Read frameTick so Compose redraws translated positions each frame.
            @Suppress("UNUSED_EXPRESSION")
            frameTick
            val topPadPx = heightPx * 0.08f
            val usableHeightPx = (heightPx * 0.84f).coerceAtLeast(1f)
            val laneStridePx = usableHeightPx / laneCount

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.horizontalGradient(
                                0f to Color.Transparent,
                                0.07f to Color.Black,
                                0.93f to Color.Black,
                                1f to Color.Transparent,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
            ) {
                for (item in engine.active) {
                    key(item.uid) {
                        val laneY = topPadPx + item.lane * laneStridePx
                        DanmakuPill(
                            entry = item.entry,
                            textStyle = textStyle,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .wrapContentWidth(unbounded = true, align = Alignment.Start)
                                .graphicsLayer {
                                    translationX = item.xPx
                                    translationY = laneY
                                },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DanmakuPill(
    entry: DanmakuEntry,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
) {
    val pillShape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .clip(pillShape)
            .background(
                if (entry.highlighted) Color.Black.copy(alpha = 0.52f)
                else Color.Black.copy(alpha = 0.40f),
            )
            .border(
                width = 0.5.dp,
                color = Color.White.copy(alpha = if (entry.highlighted) 0.26f else 0.15f),
                shape = pillShape,
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (entry.highlighted) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFFD166)),
            )
        }
        Text(
            text = entry.text,
            style = textStyle,
            color = Color.White.copy(alpha = 0.95f),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
