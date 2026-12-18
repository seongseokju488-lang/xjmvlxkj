package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val RoyalDarkColorScheme = darkColorScheme(
    primary = ParchmentGold,
    onPrimary = ObsidianDeep,
    primaryContainer = ParchmentGoldDim,
    onPrimaryContainer = IvoryText,
    secondary = ImperialCrimsonBright,
    onSecondary = IvoryText,
    secondaryContainer = ImperialCrimsonDark,
    onSecondaryContainer = IvoryText,
    tertiary = CobaltDiplomacy,
    onTertiary = IvoryText,
    background = ObsidianDeep,
    onBackground = IvoryText,
    surface = SlateAbyss,
    onSurface = IvoryText,
    surfaceVariant = SlateSurface,
    onSurfaceVariant = SlateSecondaryText,
    surfaceContainerLowest = ObsidianDeep,
    surfaceContainerLow = SlateAbyss,
    surfaceContainer = SlateSurface,
    surfaceContainerHigh = SlateSurfaceElevated,
    surfaceContainerHighest = SlateBorder,
    outline = SlateBorder,
    outlineVariant = SlateMuted,
    error = ImperialCrimsonBright,
    onError = IvoryText
)

val RoyalShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun WeightOfTheCrownTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RoyalDarkColorScheme,
        typography = Typography,
        shapes = RoyalShapes,
        content = content
    )
}
