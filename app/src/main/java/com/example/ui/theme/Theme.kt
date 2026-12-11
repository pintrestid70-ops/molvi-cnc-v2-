package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class MolviExtendedColors(
    val ink: Color = Ink,
    val steel: Color = Steel,
    val teal: Color = Teal,
    val darkTeal: Color = DarkTeal,
    val orangeAccent: Color = OrangeAccent,
    val paper: Color = Paper,
    val line: Color = Line,
    val danger: Color = Danger,
    val footerBg: Color = FooterBg,
    val mutedText: Color = MutedText,
    val success: Color = SuccessGreen,
    val warning: Color = WarningAmber
)

val LocalMolviColors = staticCompositionLocalOf { MolviExtendedColors() }

val MolviShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun MolviCncTheme(
    primaryHex: String? = null,
    accentHex: String? = null,
    headerHex: String? = null,
    content: @Composable () -> Unit
) {
    val primaryColor = parseHexColorOrDefault(primaryHex, Teal)
    val accentColor = parseHexColorOrDefault(accentHex, OrangeAccent)
    val headerColor = parseHexColorOrDefault(headerHex, Ink)

    val colorScheme = lightColorScheme(
        primary = primaryColor,
        onPrimary = Color.White,
        primaryContainer = SoftTealBg,
        onPrimaryContainer = DarkTeal,
        secondary = Steel,
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE2E8F0),
        onSecondaryContainer = Ink,
        tertiary = accentColor,
        onTertiary = Color.White,
        tertiaryContainer = SoftOrangeBg,
        onTertiaryContainer = Color(0xFF7C2D12),
        background = Paper,
        onBackground = Ink,
        surface = CardSurface,
        onSurface = Ink,
        surfaceVariant = Color(0xFFEDF1F5),
        onSurfaceVariant = Steel,
        outline = Line,
        outlineVariant = Color(0xFFE5EAF0),
        error = Danger,
        onError = Color.White,
        errorContainer = SoftDangerBg,
        onErrorContainer = Danger
    )

    val extended = MolviExtendedColors(
        ink = headerColor,
        teal = primaryColor,
        orangeAccent = accentColor
    )

    CompositionLocalProvider(LocalMolviColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MolviTypography,
            shapes = MolviShapes,
            content = content
        )
    }
}
