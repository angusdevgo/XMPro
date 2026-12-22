package teikengstudio.xmpro.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

/**
 * Restrained translucent dock surface used solely for the floating bottom chrome
 * ([PlayerBar] and [FloatingBottomBar]): solid-leaning fill, single hairline edge,
 * and tight colorless elevation without heavy glassmorphism gradients.
 */
@Composable
internal fun Modifier.dockSurface(
    radius: Dp = 24.dp,
    elevation: Dp? = null,
): Modifier {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.25f
    val shape = RoundedCornerShape(radius)
    val fill = if (isDark) {
        scheme.surfaceContainerHigh.copy(alpha = 0.94f)
    } else {
        Color.White.copy(alpha = 0.96f)
    }
    val stroke = if (isDark) {
        scheme.outlineVariant.copy(alpha = 0.55f)
    } else {
        scheme.outlineVariant.copy(alpha = 0.65f)
    }
    val elev = elevation ?: if (isDark) 6.dp else 4.dp
    return shadow(
        elevation = elev,
        shape = shape,
        ambientColor = Color.Black.copy(alpha = if (isDark) 0.30f else 0.08f),
        spotColor = Color.Black.copy(alpha = if (isDark) 0.36f else 0.12f),
    )
        .clip(shape)
        .background(fill)
        .border(0.6.dp, stroke, shape)
}

/**
 * Subtle blurred artwork wash that fades quickly into the page's [surface] colour.
 */
@Composable
internal fun ArtworkBackdrop(
    coverUrl: String?,
    modifier: Modifier = Modifier,
    topAlpha: Float = 0.68f,
    midAlpha: Float = 0.92f,
) {
    val surface = MaterialTheme.colorScheme.surface
    val isOled = surface == Color.Black
    val ambientFallback = MaterialTheme.colorScheme.primaryContainer.copy(
        alpha = if (isOled) 0.10f else 0.16f,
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
                    .blur(32.dp),
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to surface.copy(alpha = if (isOled) 0.78f else topAlpha),
                            0.55f to surface.copy(alpha = if (isOled) 0.94f else midAlpha),
                            0.90f to surface,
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
                            0.60f to Color.Transparent,
                        ),
                    ),
            )
        }
    }
}

/**
 * Unified bottom sheet used across every screen in the app: flush bottom edge,
 * clean 24dp top corners, solid opaque surface, and consistent drag handle.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppBottomSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
        tonalElevation = 0.dp,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(scheme.outlineVariant.copy(alpha = 0.85f)),
                )
            }
            content()
            Spacer(Modifier.height(8.dp))
        }
    }
}
