package com.ownwave.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.ownwave.app.R
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Monochrome "glass" palette: black canvas, white accents, frosted translucent surfaces. */
object Wave {
    val Accent = Color.White
    val OnAccent = Color.Black
    // Kept for older call sites; in the monochrome theme they're all white/silver.
    val Violet = Color.White
    val Cyan = Color.White
    val Pink = Color(0xFFD4D4D4)
    val Background = Color(0xFF0B0B0C)
    val Surface = Color(0xFF151517)
    val SurfaceHigh = Color(0xFF1F1F22)
    val TextPrimary = Color(0xFFF5F5F5)
    val TextSecondary = Color(0xFF9B9B9B)
    val Danger = Color(0xFFFF6B6B)
    val brush = Brush.linearGradient(listOf(Color.White, Color(0xFFB8B8B8)))
    val GlassFill = Color.White.copy(alpha = 0.07f)
    val GlassBorder = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.04f)))
    /** Neutral greys for generated art (playlists, folders, placeholders). */
    val greyGradient = Brush.linearGradient(listOf(Color(0xFF3A3A3A), Color(0xFF121212)))
    val silverGradient = Brush.linearGradient(listOf(Color(0xFFEDEDED), Color(0xFF8E8E8E)))

    fun desaturate(amount: Float): ColorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(amount) })
}

/** Frosted-glass surface: translucent white fill with a soft light edge. */
fun Modifier.glass(shape: Shape = RoundedCornerShape(16.dp), alpha: Float = 0.07f, border: Dp = 0.7.dp): Modifier =
    this.clip(shape).background(Color.White.copy(alpha = alpha), shape).border(border, Wave.GlassBorder, shape)

private val colors = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF2A2A2A),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFD4D4D4),
    onSecondary = Color.Black,
    tertiary = Color(0xFFBDBDBD),
    background = Wave.Background,
    onBackground = Wave.TextPrimary,
    surface = Wave.Background,
    onSurface = Wave.TextPrimary,
    surfaceVariant = Wave.SurfaceHigh,
    onSurfaceVariant = Wave.TextSecondary,
    surfaceContainerLowest = Color(0xFF030303),
    surfaceContainerLow = Color(0xFF0C0C0C),
    surfaceContainer = Wave.Surface,
    surfaceContainerHigh = Wave.SurfaceHigh,
    surfaceContainerHighest = Color(0xFF262626),
    outline = Color(0xFF3A3A3A),
    outlineVariant = Color(0xFF242424),
    error = Wave.Danger,
)

val Poppins = FontFamily(
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
    Font(R.font.poppins_bold, FontWeight.Bold),
    Font(R.font.poppins_extrabold, FontWeight.ExtraBold),
    Font(R.font.poppins_extrabold, FontWeight.Black),
)

private val base = Typography()
private fun TextStyle.p(weight: FontWeight, size: Int? = null, spacing: Float = 0f) =
    copy(fontFamily = Poppins, fontWeight = weight, letterSpacing = spacing.sp, fontSize = size?.sp ?: fontSize)
private val typography = Typography(
    displayLarge = base.displayLarge.p(FontWeight.Bold),
    displayMedium = base.displayMedium.p(FontWeight.Bold),
    displaySmall = base.displaySmall.p(FontWeight.Bold, spacing = -1f),
    headlineLarge = base.headlineLarge.p(FontWeight.Bold, 30, -0.8f),
    headlineMedium = base.headlineMedium.p(FontWeight.SemiBold, 26, -0.5f),
    headlineSmall = base.headlineSmall.p(FontWeight.SemiBold, 22, -0.3f),
    titleLarge = base.titleLarge.p(FontWeight.SemiBold, 20, -0.2f),
    titleMedium = base.titleMedium.p(FontWeight.Medium, 16),
    titleSmall = base.titleSmall.p(FontWeight.Medium, 14),
    bodyLarge = base.bodyLarge.p(FontWeight.Normal, 15),
    bodyMedium = base.bodyMedium.p(FontWeight.Normal, 14),
    bodySmall = base.bodySmall.p(FontWeight.Normal, 12),
    labelLarge = base.labelLarge.p(FontWeight.Medium, 14),
    labelMedium = base.labelMedium.p(FontWeight.Medium, 12),
    labelSmall = base.labelSmall.p(FontWeight.Medium, 11),
)

@Composable
fun OwnWaveTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography) {
        CompositionLocalProvider(LocalContentColor provides Wave.TextPrimary, content = content)
    }
}

val SectionTitle: TextStyle
    @Composable get() = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp)
