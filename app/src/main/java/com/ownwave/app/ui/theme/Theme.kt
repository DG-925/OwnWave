package com.ownwave.app.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object Wave {
    val Violet = Color(0xFF8B6CFF)
    val Cyan = Color(0xFF22D3EE)
    val Pink = Color(0xFFF472B6)
    val Background = Color(0xFF0A0A0F)
    val Surface = Color(0xFF14141C)
    val SurfaceHigh = Color(0xFF1E1E29)
    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xFFA1A1B3)
    val brush = Brush.linearGradient(listOf(Violet, Cyan))
}

private val colors = darkColorScheme(
    primary = Wave.Violet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2A2152),
    onPrimaryContainer = Color(0xFFE3DCFF),
    secondary = Wave.Cyan,
    onSecondary = Color(0xFF00141A),
    tertiary = Wave.Pink,
    background = Wave.Background,
    onBackground = Wave.TextPrimary,
    surface = Wave.Background,
    onSurface = Wave.TextPrimary,
    surfaceVariant = Wave.SurfaceHigh,
    onSurfaceVariant = Wave.TextSecondary,
    surfaceContainerLowest = Color(0xFF07070B),
    surfaceContainerLow = Color(0xFF101017),
    surfaceContainer = Wave.Surface,
    surfaceContainerHigh = Wave.SurfaceHigh,
    surfaceContainerHighest = Color(0xFF282836),
    outline = Color(0xFF3A3A4A),
    outlineVariant = Color(0xFF26263A),
)

private val base = Typography()
private val typography = Typography(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp),
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    bodyMedium = base.bodyMedium,
    bodySmall = base.bodySmall,
)

@Composable
fun OwnWaveTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography) {
        CompositionLocalProvider(LocalContentColor provides Wave.TextPrimary, content = content)
    }
}

val SectionTitle: TextStyle
    @Composable get() = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp)
