package com.ownwave.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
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
 * Light monochrome palette: warm off-white canvas, white cards, black ink and black accents.
 * (Names are kept from the earlier dark theme so every screen picks the new look up.)
 */
object Wave {
    val Ink = Color(0xFF111111)
    val Accent = Ink
    val OnAccent = Color.White
    val Violet = Ink
    val Cyan = Ink
    val Pink = Color(0xFF555555)
    val Background = Color(0xFFF2F1EE)
    val Surface = Color.White
    val SurfaceHigh = Color(0xFFE7E5E1)
    val TextPrimary = Ink
    val TextSecondary = Color(0xFF6E6E6E)
    val Danger = Color(0xFFE5393B)
    val Heart = Color(0xFFE63B2E)
    val brush = Brush.linearGradient(listOf(Color(0xFF2A2A2A), Color(0xFF0E0E0E)))
    val GlassFill = Color.White
    val GlassBorder = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.06f), Color.Black.copy(alpha = 0.03f)))
    /** Generated art for playlists, folders and placeholders. */
    val greyGradient = Brush.linearGradient(listOf(Color(0xFFE9E7E3), Color(0xFFD2CFC9)))
    val silverGradient = Brush.linearGradient(listOf(Color(0xFF2B2B2B), Color(0xFF0C0C0C)))

    fun desaturate(amount: Float): ColorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(amount) })
}

/** A soft white card with a hairline edge (the light version of the old glass panels). */
fun Modifier.glass(shape: Shape = RoundedCornerShape(16.dp), alpha: Float = 0.07f, border: Dp = 0.7.dp): Modifier =
    this.clip(shape).background(Color.White.copy(alpha = (0.80f + alpha).coerceAtMost(1f)), shape).border(border, Wave.GlassBorder, shape)

private val colors = lightColorScheme(
    primary = Wave.Ink,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7E5E1),
    onPrimaryContainer = Wave.Ink,
    secondary = Color(0xFF444444),
    onSecondary = Color.White,
    tertiary = Color(0xFF666666),
    background = Wave.Background,
    onBackground = Wave.Ink,
    surface = Wave.Background,
    onSurface = Wave.Ink,
    surfaceVariant = Wave.SurfaceHigh,
    onSurfaceVariant = Wave.TextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8F7F5),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFEDEBE7),
    outline = Color(0xFFCFCCC7),
    outlineVariant = Color(0xFFE3E0DC),
    error = Wave.Danger,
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
