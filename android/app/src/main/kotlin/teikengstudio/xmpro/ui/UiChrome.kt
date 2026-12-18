package teikengstudio.xmpro.ui

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

/**
 * Shared visual tokens for static Liquid Glass surfaces (docks, floating bars,
 * top circular icon buttons) with zero runtime blur-pass overhead.
 */
internal data class GlassSurfaceStyle(
    val fill: Brush,
    val border: Brush,
    val shadowAmbient: Color,
    val shadowSpot: Color,
    val isDark: Boolean,
)

@Composable
internal fun rememberGlassSurfaceStyle(frosted: Boolean = false): GlassSurfaceStyle {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.25f
    return remember(scheme.surface, scheme.surfaceContainerHigh, scheme.surfaceContainer, scheme.surfaceContainerLow, scheme.outlineVariant, isDark, frosted) {
        if (frosted) {
            val top = if (isDark) {
                scheme.surfaceContainerHigh.copy(alpha = 0.92f)
            } else {
                Color.White.copy(alpha = 0.94f)
            }
            val bottom = if (isDark) {
                scheme.surfaceContainer.copy(alpha = 0.88f)
            } else {
                scheme.surfaceContainerLow.copy(alpha = 0.90f)
            }
            GlassSurfaceStyle(
                fill = Brush.verticalGradient(listOf(top, bottom)),
                border = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = if (isDark) 0.22f else 0.96f),
                    0.52f to Color.White.copy(alpha = if (isDark) 0.08f else 0.50f),
                    1f to if (isDark) Color.White.copy(alpha = 0.10f) else scheme.outlineVariant.copy(alpha = 0.52f),
                ),
                shadowAmbient = Color.Black.copy(alpha = if (isDark) 0.42f else 0.10f),
                shadowSpot = Color.Black.copy(alpha = if (isDark) 0.52f else 0.16f),
                isDark = isDark,
            )
        } else if (isDark) {
            GlassSurfaceStyle(
                fill = Brush.verticalGradient(
                    listOf(
                        scheme.surfaceContainerHigh.copy(alpha = 0.78f),
                        scheme.surfaceContainerLow.copy(alpha = 0.72f),
                    ),
                ),
                border = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.22f),
                        Color.White.copy(alpha = 0.06f),
                    ),
                ),
                shadowAmbient = Color.Black.copy(alpha = 0.36f),
                shadowSpot = Color.Black.copy(alpha = 0.48f),
                isDark = true,
            )
        } else {
            GlassSurfaceStyle(
                fill = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.88f),
                        scheme.surfaceContainerLow.copy(alpha = 0.82f),
                    ),
                ),
                border = Brush.verticalGradient(
                    listOf(
                        Color.White,
                        scheme.outlineVariant.copy(alpha = 0.48f),
                    ),
                ),
                shadowAmbient = Color.Black.copy(alpha = 0.08f),
                shadowSpot = Color.Black.copy(alpha = 0.12f),
                isDark = false,
            )
        }
    }
}

/** Static Liquid Glass pill / card modifier for floating controls and docks. */
@Composable
internal fun Modifier.glassDock(
    radius: Dp,
    frosted: Boolean = false,
    elevation: Dp? = null,
): Modifier {
    val glass = rememberGlassSurfaceStyle(frosted = frosted)
    val shape = RoundedCornerShape(radius)
    val elev = elevation ?: if (glass.isDark) 10.dp else 8.dp
    return shadow(
        elevation = elev,
        shape = shape,
        ambientColor = glass.shadowAmbient,
        spotColor = glass.shadowSpot,
    )
        .clip(shape)
        .background(glass.fill)
        .border(0.6.dp, glass.border, shape)
}

/** Circular Liquid Glass icon button (38dp disc inside 44dp touch target). */
@Composable
internal fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    iconSize: Dp = 20.dp,
    discSize: Dp = 38.dp,
) {
    val glass = rememberGlassSurfaceStyle(frosted = false)
    Box(
        modifier = modifier
            .size(44.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(discSize)
                .shadow(
                    elevation = if (glass.isDark) 6.dp else 4.dp,
                    shape = CircleShape,
                    ambientColor = glass.shadowAmbient,
                    spotColor = glass.shadowSpot,
                )
                .clip(CircleShape)
                .background(glass.fill)
                .border(0.6.dp, glass.border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(iconSize),
                tint = tint,
            )
        }
    }
}

/** Floating static Liquid Glass tool island used on the full-screen player. */
@Composable
internal fun PlayerGlassDock(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .glassDock(radius = 27.dp, frosted = true, elevation = 8.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        content = content,
    )
}

/**
 * Blurred artwork backdrop that seamlessly fades into the page's [surface] colour.
 * Uses native RenderEffect blur on Android 12+ and gracefully falls back to a soft
 * ambient tint on older APIs.
 */
@Composable
internal fun ArtworkBackdrop(
    coverUrl: String?,
    modifier: Modifier = Modifier,
    topAlpha: Float = 0.58f,
    midAlpha: Float = 0.86f,
) {
    val surface = MaterialTheme.colorScheme.surface
    val isOled = surface == Color.Black
    val ambientFallback = MaterialTheme.colorScheme.primaryContainer.copy(
        alpha = if (isOled) 0.14f else 0.24f,
    )
    Box(modifier.clipToBounds()) {
        if (!coverUrl.isNullOrEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AsyncImage(
                model = coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 4.dp)
                    .blur(28.dp),
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to surface.copy(alpha = if (isOled) 0.72f else topAlpha),
                            0.52f to surface.copy(alpha = if (isOled) 0.90f else midAlpha),
                            0.92f to surface,
                            1f to surface,
                        ),
                    ),
            )
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to ambientFallback,
                            0.65f to Color.Transparent,
                        ),
                    ),
            )
        }
    }
}

/**
 * Floating rounded bottom sheet container with subtle border and uniform inset margin,
 * replacing flush full-width modal drawers across player and settings panels.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FloatingModalSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        dragHandle = null,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = scheme.surfaceContainerLow,
            contentColor = scheme.onSurface,
            border = BorderStroke(0.6.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 36.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(scheme.outlineVariant.copy(alpha = 0.8f)),
                    )
                }
                content()
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}
