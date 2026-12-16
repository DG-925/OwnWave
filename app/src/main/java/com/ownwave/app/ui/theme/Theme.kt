package com.ownwave.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ownwave.app.R

/**
 * Dark palette in the style of big streaming apps: #121212 canvas, #1E1E1E cards, white text and accents.
 * (Names are kept from the earlier dark theme so every screen picks the new look up.)
 */
object Wave {
    /** "Ink" is the main content/accent colour: white on the dark theme. */
    val Ink = Color.White
    val Accent = Ink
    val OnAccent = Color.Black
    /** Accent for icons, play buttons, switches and the active tab (user-selectable). */
    val Green: Color get() = com.ownwave.app.ui.theme.Accent.color
    val Violet = Green
    val Cyan = Green
    val Pink = Color(0xFFB3B3B3)
    val Background = Color(0xFF121212)
    val Surface = Color(0xFF1E1E1E)
    val SurfaceHigh = Color(0xFF2A2A2A)
    val TextPrimary = Color.White
    val TextSecondary = Color(0xFFB3B3B3)
    val Danger = Color(0xFFE5484D)
    val Heart = Color.White
    val brush = Brush.linearGradient(listOf(Color(0xFF4A4A4A), Color(0xFF1E1E1E)))
    val GlassFill = Color(0xFF1E1E1E)
    val GlassBorder = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.02f)))
    /** Generated art for playlists, folders and placeholders. */
    val greyGradient = Brush.linearGradient(listOf(Color(0xFF3E3E3E), Color(0xFF242424)))
    val silverGradient = Brush.linearGradient(listOf(Color(0xFF5B4AA8), Color(0xFFB7B0D9)))

    fun desaturate(amount: Float): ColorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(amount) })
}

/** A dark card surface (#1E1E1E-ish), slightly lighter with a higher [alpha]. */
fun Modifier.glass(shape: Shape = RoundedCornerShape(16.dp), alpha: Float = 0.07f, border: Dp = 0.7.dp): Modifier =
    this.clip(shape).background(Color.White.copy(alpha = (0.03f + alpha).coerceAtMost(0.3f)), shape).border(border, Wave.GlassBorder, shape)

/** The app's accent colour; screens update as soon as it changes. */
object Accent {
    val choices = listOf(
        "Green" to Color(0xFF1FDF64), "Blue" to Color(0xFF3D8BFF), "Purple" to Color(0xFFA374FF),
        "Pink" to Color(0xFFFF5FA2), "Red" to Color(0xFFFF4D4D), "Orange" to Color(0xFFFF9F2E),
        "Yellow" to Color(0xFFFFD23F), "Cyan" to Color(0xFF27D3E6), "White" to Color(0xFFF2F2F2),
    )
    var color by androidx.compose.runtime.mutableStateOf(choices[0].second)
    /** "Match cover": follow the playing song's cover colour. */
    var followCover by androidx.compose.runtime.mutableStateOf(false)
}

private val colors = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF2A2A2A),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFB3B3B3),
    onSecondary = Color.Black,
    tertiary = Color(0xFF9A9A9A),
    background = Wave.Background,
    onBackground = Color.White,
    surface = Wave.Background,
    onSurface = Color.White,
    surfaceVariant = Wave.SurfaceHigh,
    onSurfaceVariant = Wave.TextSecondary,
    surfaceContainerLowest = Color(0xFF0C0C0C),
    surfaceContainerLow = Color(0xFF181818),
    surfaceContainer = Wave.Surface,
    surfaceContainerHigh = Color(0xFF282828),
    surfaceContainerHighest = Color(0xFF333333),
    outline = Color(0xFF535353),
    outlineVariant = Color(0xFF2E2E2E),
    error = Wave.Danger,
    inverseSurface = Color.White,
    inverseOnSurface = Color.Black,
)

@OptIn(ExperimentalTextApi::class)
private fun jakarta(w: Int) = Font(R.font.plus_jakarta_sans, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

val Jakarta = FontFamily(jakarta(400), jakarta(500), jakarta(600), jakarta(700), jakarta(800))

private val base = Typography()
private fun TextStyle.j(weight: FontWeight, size: Int? = null, spacing: Float = 0f) =
    copy(fontFamily = Jakarta, fontWeight = weight, letterSpacing = spacing.sp, fontSize = size?.sp ?: fontSize)
private val typography = Typography(
    displayLarge = base.displayLarge.j(FontWeight.ExtraBold),
    displayMedium = base.displayMedium.j(FontWeight.ExtraBold),
    displaySmall = base.displaySmall.j(FontWeight.ExtraBold, spacing = -1f),
    headlineLarge = base.headlineLarge.j(FontWeight.ExtraBold, 32, -1f),
    headlineMedium = base.headlineMedium.j(FontWeight.ExtraBold, 26, -0.6f),
    headlineSmall = base.headlineSmall.j(FontWeight.Bold, 22, -0.3f),
    titleLarge = base.titleLarge.j(FontWeight.Bold, 20, -0.3f),
    titleMedium = base.titleMedium.j(FontWeight.SemiBold, 16),
    titleSmall = base.titleSmall.j(FontWeight.SemiBold, 14),
    bodyLarge = base.bodyLarge.j(FontWeight.Medium, 15),
    bodyMedium = base.bodyMedium.j(FontWeight.Normal, 14),
    bodySmall = base.bodySmall.j(FontWeight.Normal, 12),
    labelLarge = base.labelLarge.j(FontWeight.SemiBold, 14),
    labelMedium = base.labelMedium.j(FontWeight.SemiBold, 12),
    labelSmall = base.labelSmall.j(FontWeight.SemiBold, 11),
)

@Composable
fun OwnWaveTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography) {
        CompositionLocalProvider(LocalContentColor provides Wave.Ink, content = content)
    }
}

val SectionTitle: TextStyle
    @Composable get() = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp)
