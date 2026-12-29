package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Immutable
data class SemanticColors(
    val udhaar: Color,
    val udhaarContainer: Color,
    val udhaarBorder: Color,
    val jama: Color,
    val jamaContainer: Color,
    val jamaBorder: Color,
    val cardBorder: Color,
    val whatsapp: Color,
    val whatsappContainer: Color,
    val heroStart: Color,
    val heroEnd: Color
)

private val LightSemanticColors = SemanticColors(
    udhaar = UdhaarRed,
    udhaarContainer = UdhaarContainer,
    udhaarBorder = UdhaarBorder,
    jama = JamaGreen,
    jamaContainer = JamaContainer,
    jamaBorder = JamaBorder,
    cardBorder = BorderHairline,
    whatsapp = WhatsAppGreen,
    whatsappContainer = WhatsAppContainer,
    heroStart = BrandBlueDark,
    heroEnd = BrandBlueLight
)

private val DarkSemanticColors = SemanticColors(
    udhaar = Color(0xFFFF8077),
    udhaarContainer = DarkUdhaarContainer,
    udhaarBorder = Color(0xFF6B2A26),
    jama = Color(0xFF4CE09B),
    jamaContainer = DarkJamaContainer,
    jamaBorder = Color(0xFF1E5D40),
    cardBorder = DarkBorder,
    whatsapp = Color(0xFF42D674),
    whatsappContainer = Color(0xFF113123),
    heroStart = Color(0xFF0A2463),
    heroEnd = Color(0xFF155EEF)
)

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = BrandBlueContainer,
    onPrimaryContainer = OnBrandBlueContainer,
    secondary = Color(0xFF2E5AA8),
    onSecondary = Color.White,
    secondaryContainer = SurfaceSubtle,
    onSecondaryContainer = InkPrimary,
    tertiary = JamaGreen,
    onTertiary = Color.White,
    background = SkyTint,
    onBackground = InkPrimary,
    surface = SurfaceWhite,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceSubtle,
    onSurfaceVariant = InkSecondary,
    outline = BorderHairline,
    outlineVariant = Color(0xFFEAF0F9),
    error = UdhaarRed,
    onError = Color.White,
    errorContainer = UdhaarContainer,
    onErrorContainer = UdhaarRedDark
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkInkPrimary,
    secondary = Color(0xFF9CB6E8),
    onSecondary = Color(0xFF0A224F),
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkInkPrimary,
    tertiary = Color(0xFF4CE09B),
    onTertiary = Color(0xFF042D1A),
    background = DarkBackground,
    onBackground = DarkInkPrimary,
    surface = DarkSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkSecondary,
    outline = DarkBorder,
    outlineVariant = Color(0xFF1F2D46),
    error = Color(0xFFFF8077),
    onError = Color(0xFF4D0A06),
    errorContainer = DarkUdhaarContainer,
    onErrorContainer = Color(0xFFFFD5D1)
)

val SmartKhataShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun SmartKhataTheme(
    isUrdu: Boolean = false,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors
    val layoutDirection = if (isUrdu) LayoutDirection.Rtl else LayoutDirection.Ltr
    val typography = buildAppTypography(isUrdu = isUrdu)

    CompositionLocalProvider(
        LocalSemanticColors provides semanticColors,
        LocalLayoutDirection provides layoutDirection
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = SmartKhataShapes,
            content = content
        )
    }
}

object SmartKhataThemeExtras {
    val semantic: SemanticColors
        @Composable get() = LocalSemanticColors.current
}
