package it.fuoricampo.ai

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

/**
 * Alfred visual system.
 *
 * The palette and shapes are centralized so individual screens do not
 * introduce slightly different versions of the same component.
 */
object AlfredPalette {
    val Charcoal = Color(0xFF0B0B0E)
    val Burgundy = Color(0xFF6B1E24)
    val Ivory = Color(0xFFE8D9C3)
    val AntiqueGold = Color(0xFFC9A86A)
    val Slate = Color(0xFF3A3A3F)

    val Surface = Color(0xFF17171B)
    val SurfaceRaised = Color(0xFF202025)
    val MutedText = Color(0xFFB7AA9A)
    val Divider = Color(0xFF51464A)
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
 * The bundled variable fonts keep Alfred's editorial typography consistent
 * across devices and work offline. Their source licenses live in
 * app/src/main/assets/font-licenses.
 */
@OptIn(ExperimentalTextApi::class)
private fun variableFontFamily(
    resource:Int,
    weights:List<FontWeight>,
    width:Float?=null
):FontFamily=FontFamily(weights.map{weight->
    val settings=if(width==null){
        FontVariation.Settings(FontVariation.weight(weight.weight))
    }else{
        FontVariation.Settings(
            FontVariation.weight(weight.weight),
            FontVariation.width(width)
        )
    }
    Font(resource,weight=weight,variationSettings=settings)
})

private val AlfredDisplayFont=variableFontFamily(
    R.font.playfair_display,
    listOf(FontWeight.Normal,FontWeight.Medium,FontWeight.SemiBold,FontWeight.Bold,FontWeight.ExtraBold,FontWeight.Black)
)
private val AlfredSansFont=variableFontFamily(
    R.font.ibm_plex_sans,
    listOf(FontWeight.Thin,FontWeight.Light,FontWeight.Normal,FontWeight.Medium,FontWeight.SemiBold,FontWeight.Bold),
    width=100f
)

private val AlfredTypography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = AlfredDisplayFont, fontWeight = FontWeight.Normal),
        displayMedium = displayMedium.copy(fontFamily = AlfredDisplayFont, fontWeight = FontWeight.Normal),
        displaySmall = displaySmall.copy(fontFamily = AlfredDisplayFont, fontWeight = FontWeight.Normal),
        headlineLarge = headlineLarge.copy(fontFamily = AlfredDisplayFont, fontWeight = FontWeight.Normal),
        headlineMedium = headlineMedium.copy(fontFamily = AlfredDisplayFont, fontWeight = FontWeight.Normal),
        headlineSmall = headlineSmall.copy(fontFamily = AlfredDisplayFont, fontWeight = FontWeight.Normal),
        titleLarge = titleLarge.copy(fontFamily = AlfredDisplayFont, fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontFamily = AlfredSansFont, fontWeight = FontWeight.SemiBold),
        titleSmall = titleSmall.copy(fontFamily = AlfredSansFont, fontWeight = FontWeight.Medium),
        bodyLarge = bodyLarge.copy(fontFamily = AlfredSansFont),
        bodyMedium = bodyMedium.copy(fontFamily = AlfredSansFont),
        bodySmall = bodySmall.copy(fontFamily = AlfredSansFont),
        labelLarge = labelLarge.copy(fontFamily = AlfredSansFont, fontWeight = FontWeight.Medium),
        labelMedium = labelMedium.copy(fontFamily = AlfredSansFont),
        labelSmall = labelSmall.copy(fontFamily = AlfredSansFont)
    )
}

private val AlfredShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(9.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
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
