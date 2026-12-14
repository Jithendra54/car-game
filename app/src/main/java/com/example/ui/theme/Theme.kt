package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ApexDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianAsphalt,
    primaryContainer = DeepCyan,
    onPrimaryContainer = TitaniumWhite,
    secondary = HyperMagenta,
    onSecondary = TitaniumWhite,
    secondaryContainer = ColorTokens.MagentaContainer,
    onSecondaryContainer = TitaniumWhite,
    tertiary = ChampionshipGold,
    onTertiary = ObsidianAsphalt,
    tertiaryContainer = ColorTokens.GoldContainer,
    onTertiaryContainer = ChampionshipGold,
    background = ObsidianAsphalt,
    onBackground = TitaniumWhite,
    surface = CarbonPanel,
    onSurface = TitaniumWhite,
    surfaceVariant = CarbonElevated,
    onSurfaceVariant = TelemetrySlate,
    outline = CarbonBorder,
    outlineVariant = DimAsphalt,
    error = RedlineCrimson,
    onError = TitaniumWhite
)

private object ColorTokens {
    val MagentaContainer = androidx.compose.ui.graphics.Color(0xFF4B0C2A)
    val GoldContainer = androidx.compose.ui.graphics.Color(0xFF3A2900)
}

val ApexShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ApexNeonTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ApexDarkColorScheme,
        typography = AppTypography,
        shapes = ApexShapes,
        content = content
    )
}
