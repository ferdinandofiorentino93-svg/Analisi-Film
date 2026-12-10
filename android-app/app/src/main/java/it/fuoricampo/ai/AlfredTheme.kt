package it.fuoricampo.ai

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape

/**
 * Alfred visual system.
 *
 * The palette and shapes are centralized so individual screens do not
 * introduce slightly different versions of the same component.
 */
object AlfredPalette {
    val Charcoal = Color(0xFF090A0D)
    val Burgundy = Color(0xFF641E2A)
    val Ivory = Color(0xFFF0E6D7)
    val AntiqueGold = Color(0xFFD0AD70)
    val Slate = Color(0xFF39343A)

    val Surface = Color(0xFF151419)
    val SurfaceRaised = Color(0xFF211E24)
    val MutedText = Color(0xFFBDB1A4)
    val Divider = Color(0xFF54464A)
    val Success = Color(0xFF9FB79C)
    val Error = Color(0xFFE59B89)
}

private val AlfredColorScheme = darkColorScheme(
    primary = AlfredPalette.AntiqueGold,
    onPrimary = AlfredPalette.Charcoal,
    secondary = AlfredPalette.Ivory,
    onSecondary = AlfredPalette.Charcoal,
    tertiary = AlfredPalette.Burgundy,
    onTertiary = AlfredPalette.Ivory,
    background = AlfredPalette.Charcoal,
    onBackground = AlfredPalette.Ivory,
    surface = AlfredPalette.Surface,
    onSurface = AlfredPalette.Ivory,
    surfaceVariant = AlfredPalette.Slate,
    onSurfaceVariant = AlfredPalette.MutedText,
    outline = AlfredPalette.Divider,
    error = AlfredPalette.Error
)

/**
 * Uses platform serif/sans families as robust fallbacks. The visual system
 * can adopt bundled Playfair Display / IBM Plex font files later without
 * changing individual screens.
 */
private val AlfredTypography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal),
        displayMedium = displayMedium.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal),
        displaySmall = displaySmall.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal),
        headlineLarge = headlineLarge.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal),
        headlineMedium = headlineMedium.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal),
        headlineSmall = headlineSmall.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal, letterSpacing = 0.15.sp),
        titleLarge = titleLarge.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp),
        titleMedium = titleMedium.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold),
        titleSmall = titleSmall.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium),
        bodyLarge = bodyLarge.copy(fontFamily = FontFamily.SansSerif),
        bodyMedium = bodyMedium.copy(fontFamily = FontFamily.SansSerif),
        bodySmall = bodySmall.copy(fontFamily = FontFamily.SansSerif),
        labelLarge = labelLarge.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium),
        labelMedium = labelMedium.copy(fontFamily = FontFamily.SansSerif),
        labelSmall = labelSmall.copy(fontFamily = FontFamily.SansSerif, letterSpacing = 0.45.sp)
    )
}

private val AlfredShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(9.dp),
    medium = RoundedCornerShape(13.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun AlfredTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AlfredColorScheme,
        typography = AlfredTypography,
        shapes = AlfredShapes,
        content = content
    )
}
