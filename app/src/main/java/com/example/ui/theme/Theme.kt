package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val RoboCraftColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = BlueprintMidnight,
    primaryContainer = ElectricCyanContainer,
    onPrimaryContainer = ElectricCyan,
    secondary = IndustrialAmber,
    onSecondary = BlueprintMidnight,
    secondaryContainer = IndustrialAmberContainer,
    onSecondaryContainer = IndustrialAmber,
    tertiary = EmeraldOptimal,
    onTertiary = BlueprintMidnight,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = EmeraldOptimal,
    error = SignalCrimson,
    onError = TextPrimary,
    errorContainer = SignalCrimsonContainer,
    onErrorContainer = SignalCrimson,
    background = BlueprintMidnight,
    onBackground = TextPrimary,
    surface = BlueprintSurface,
    onSurface = TextPrimary,
    surfaceVariant = BlueprintSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = BlueprintMidnight,
    surfaceContainerLow = BlueprintSurface,
    surfaceContainer = BlueprintSurfaceHigh,
    surfaceContainerHigh = BlueprintSurfaceHighest,
    outline = BlueprintOutline,
    outlineVariant = BlueprintOutline.copy(alpha = 0.55f)
)

private val RoboCraftShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun RoboCraftTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RoboCraftColorScheme,
        typography = RoboCraftTypography,
        shapes = RoboCraftShapes,
        content = content
    )
}
