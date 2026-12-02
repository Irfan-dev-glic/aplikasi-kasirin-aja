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
import androidx.compose.ui.unit.dp

@Immutable
data class KasirinExtendedColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val border: Color,
    val mutedText: Color,
)

private val LightExtendedColors = KasirinExtendedColors(
    success = EmeraldSuccess,
    onSuccess = Color.White,
    successContainer = EmeraldSuccessSoft,
    onSuccessContainer = EmeraldSuccessDark,
    warning = AmberWarning,
    onWarning = Color.White,
    warningContainer = AmberWarningSoft,
    onWarningContainer = AmberWarningDark,
    border = SlateBorder,
    mutedText = SlateMuted,
)

private val DarkExtendedColors = KasirinExtendedColors(
    success = Color(0xFF34D399),
    onSuccess = Color(0xFF022C22),
    successContainer = Color(0xFF064E3B),
    onSuccessContainer = Color(0xFFA7F3D0),
    warning = Color(0xFFFBBF24),
    onWarning = Color(0xFF451A03),
    warningContainer = Color(0xFF78350F),
    onWarningContainer = Color(0xFFFEF3C7),
    border = DarkSlateBorder,
    mutedText = DarkTextSecondary,
)

val LocalKasirinColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = Color.White,
    primaryContainer = IndigoPrimarySoft,
    onPrimaryContainer = IndigoPrimaryDark,
    secondary = EmeraldSuccess,
    onSecondary = Color.White,
    secondaryContainer = EmeraldSuccessSoft,
    onSecondaryContainer = EmeraldSuccessDark,
    tertiary = AmberWarning,
    onTertiary = Color.White,
    tertiaryContainer = AmberWarningSoft,
    onTertiaryContainer = AmberWarningDark,
    error = RedDanger,
    onError = Color.White,
    errorContainer = RedDangerSoft,
    onErrorContainer = RedDangerDark,
    background = SlateBackground,
    onBackground = SlateHeading,
    surface = WhiteSurface,
    onSurface = SlateBody,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = SlateMuted,
    outline = SlateBorder,
    outlineVariant = SlateBorder,
)

private val DarkColorScheme = darkColorScheme(
    primary = IndigoDarkPrimary,
    onPrimary = Color(0xFF1E1B4B),
    primaryContainer = IndigoDarkContainer,
    onPrimaryContainer = IndigoPrimarySoft,
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF022C22),
    secondaryContainer = Color(0xFF064E3B),
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF451A03),
    tertiaryContainer = Color(0xFF78350F),
    onTertiaryContainer = Color(0xFFFEF3C7),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = DarkSlateBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSlateSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSlateSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkSlateBorder,
    outlineVariant = DarkSlateBorder,
)

val KasirinShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun KasirinTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalKasirinColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KasirinTypography,
            shapes = KasirinShapes,
            content = content,
        )
    }
}
