package teikengstudio.xmpro.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Brand default seed aligned with XMPro's pine-mint launcher icon. */
val DefaultSeedColor = Color(0xFF2E8B67)
val DefaultSeedArgb: Int = 0xFF2E8B67.toInt()

/** Seed presets offered in 外观；the first entry is the brand default. */
val SeedPresets: List<Pair<String, Color>> = listOf(
    "草色" to Color(0xFF2E8B67),
    "青瓷" to Color(0xFF26A69A),
    "静谧蓝" to Color(0xFF3B82F6),
    "紫罗兰" to Color(0xFF7E6BC4),
    "珊瑚" to Color(0xFFE06C6C),
    "樱粉" to Color(0xFFE56B92),
    "琥珀" to Color(0xFFE68A1E),
)

/**
 * Builds a Material 3 style scheme from a single seed colour.
 *
 * Compose Material3 has no `ColorScheme.fromSeed`, so the tonal roles are
 * derived in HSL space: the seed keeps its hue and chroma, while lightness is
 * pinned per role. That reproduces the tonal-palette look closely enough for
 * hand-picked presets without shipping a 50-swatch table.
 */
fun seededScheme(seed: Color, dark: Boolean): ColorScheme {
    val h = seed.hue()
    val s = seed.saturation().coerceIn(0.25f, 0.9f)
    fun tone(lightness: Float, chroma: Float = s): Color = hsl(h, chroma, lightness)
    return if (dark) {
        darkColorScheme(
            primary = tone(0.76f, chroma = (s * 0.68f).coerceIn(0.22f, 0.56f)),
            onPrimary = tone(0.18f, chroma = 0.45f),
            primaryContainer = tone(0.30f, chroma = (s * 0.48f).coerceIn(0.15f, 0.42f)),
            onPrimaryContainer = tone(0.90f, chroma = 0.30f),
            secondary = tone(0.74f, chroma = 0.08f),
            onSecondary = tone(0.20f, chroma = 0.08f),
            secondaryContainer = tone(0.26f, chroma = 0.07f),
            onSecondaryContainer = tone(0.88f, chroma = 0.08f),
            tertiary = tone(0.76f, chroma = (s * 0.36f).coerceIn(0.12f, 0.28f)),
            tertiaryContainer = tone(0.28f, chroma = (s * 0.30f).coerceIn(0.10f, 0.24f)),
            onTertiaryContainer = tone(0.90f, chroma = 0.20f),
            background = Color(0xFF121413),
            onBackground = Color(0xFFE4E7E5),
            surface = Color(0xFF121413),
            onSurface = Color(0xFFE4E7E5),
            surfaceVariant = Color(0xFF282B29),
            onSurfaceVariant = Color(0xFFB5BCB8),
            surfaceBright = Color(0xFF343836),
            surfaceDim = Color(0xFF121413),
            surfaceContainerLowest = Color(0xFF0D0F0E),
            surfaceContainerLow = Color(0xFF1A1D1B),
            surfaceContainer = Color(0xFF202321),
            surfaceContainerHigh = Color(0xFF272B29),
            surfaceContainerHighest = Color(0xFF313533),
            outline = Color(0xFF838A86),
            outlineVariant = Color(0xFF333835),
        )
    } else {
        lightColorScheme(
            primary = tone(0.38f, chroma = (s * 0.85f).coerceIn(0.30f, 0.64f)),
            onPrimary = Color.White,
            primaryContainer = tone(0.92f, chroma = (s * 0.42f).coerceIn(0.14f, 0.38f)),
            onPrimaryContainer = tone(0.22f, chroma = 0.42f),
            secondary = tone(0.42f, chroma = 0.08f),
            onSecondary = Color.White,
            secondaryContainer = tone(0.93f, chroma = 0.06f),
            onSecondaryContainer = tone(0.22f, chroma = 0.08f),
            tertiary = tone(0.40f, chroma = (s * 0.38f).coerceIn(0.14f, 0.30f)),
            tertiaryContainer = tone(0.92f, chroma = (s * 0.30f).coerceIn(0.12f, 0.24f)),
            onTertiaryContainer = tone(0.22f, chroma = 0.24f),
            background = Color(0xFFF7F9F8),
            onBackground = Color(0xFF1A1D1B),
            surface = Color(0xFFF7F9F8),
            onSurface = Color(0xFF1A1D1B),
            surfaceVariant = Color(0xFFECEFED),
            onSurfaceVariant = Color(0xFF5D6360),
            surfaceBright = Color.White,
            surfaceDim = Color(0xFFE4E7E5),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFFFFFFF),
            surfaceContainer = Color(0xFFF1F4F2),
            surfaceContainerHigh = Color(0xFFEAECEB),
            surfaceContainerHighest = Color(0xFFE2E6E4),
            outline = Color(0xFF8A908D),
            outlineVariant = Color(0xFFDFE3E1),
        )
    }
}

private fun Color.hsl(): Triple<Float, Float, Float> {
    val argb = toArgb()
    val r = ((argb shr 16) and 0xFF) / 255f
    val g = ((argb shr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val lightness = (max + min) / 2f
    if (max == min) return Triple(0f, 0f, lightness)
    val delta = max - min
    val saturation = if (lightness > 0.5f) delta / (2f - max - min) else delta / (max + min)
    val hue = when (max) {
        r -> ((g - b) / delta + if (g < b) 6f else 0f)
        g -> (b - r) / delta + 2f
        else -> (r - g) / delta + 4f
    } / 6f
    return Triple(hue, saturation, lightness)
}

private fun Color.hue(): Float = hsl().first

private fun Color.saturation(): Float = hsl().second

private fun hsl(hue: Float, saturation: Float, lightness: Float): Color {
    if (saturation <= 0f) {
        val v = (lightness * 255f).toInt().coerceIn(0, 255)
        return Color(v, v, v)
    }
    val q = if (lightness < 0.5f) {
        lightness * (1f + saturation)
    } else {
        lightness + saturation - lightness * saturation
    }
    val p = 2f * lightness - q
    fun channel(t: Float): Float {
        var value = t
        if (value < 0f) value += 1f
        if (value > 1f) value -= 1f
        val result = when {
            value < 1f / 6f -> p + (q - p) * 6f * value
            value < 1f / 2f -> q
            value < 2f / 3f -> p + (q - p) * (2f / 3f - value) * 6f
            else -> p
        }
        return result.coerceIn(0f, 1f)
    }
    return Color(channel(hue + 1f / 3f), channel(hue), channel(hue - 1f / 3f))
}

/**
 * @param oledBlack pure black surfaces, used when the user picks the OLED theme.
 * @param dynamicColor Android 12+ wallpaper palette; ignored on older releases.
 * @param seed user picked preset colour, used when [dynamicColor] is off.
 */
@Composable
fun XmproTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    oledBlack: Boolean = false,
    dynamicColor: Boolean = false,
    seed: Color = DefaultSeedColor,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val wallpapered = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val base = remember(darkTheme, wallpapered, seed) {
        val effectiveSeed = when {
            wallpapered && darkTheme && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                dynamicDarkColorScheme(context).primary

            wallpapered && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                dynamicLightColorScheme(context).primary

            else -> seed
        }
        seededScheme(effectiveSeed, darkTheme)
    }
    val scheme = if (darkTheme && oledBlack) {
        base.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceDim = Color.Black,
            surfaceBright = Color(0xFF202221),
            surfaceVariant = Color(0xFF1A1C1B),
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0A0B0A),
            surfaceContainer = Color(0xFF111211),
            surfaceContainerHigh = Color(0xFF1A1C1B),
            surfaceContainerHighest = Color(0xFF242625),
            outlineVariant = Color(0xFF2E312F),
        )
    } else {
        base
    }
    MaterialTheme(
        colorScheme = scheme,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(4.dp),
            small = RoundedCornerShape(8.dp),
            medium = RoundedCornerShape(12.dp),
            large = RoundedCornerShape(16.dp),
            extraLarge = RoundedCornerShape(24.dp),
        ),
        content = content,
    )
}

/**
 * Establishes the theme text colours for a screen that paints its own background.
 *
 * Screens built from a plain [androidx.compose.foundation.layout.Box] with a
 * background modifier never see a [androidx.compose.material3.Surface], so
 * `LocalContentColor` keeps Compose's default black. Every `Text` that does not
 * set its own colour then stays black in dark mode. Wrapping the screen body in
 * this provider hands those defaults back to the theme.
 */
@Composable
fun ThemedContent(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalContentColor provides MaterialTheme.colorScheme.onSurface,
        LocalTextStyle provides MaterialTheme.typography.bodyMedium,
        content = content,
    )
}
