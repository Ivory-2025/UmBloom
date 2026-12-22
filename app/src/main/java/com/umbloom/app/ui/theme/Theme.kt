package com.umbloom.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val BotanicalLightColorScheme = lightColorScheme(
    primary = BotanicalGreen,
    onPrimary = Color.White,
    primaryContainer = SageMist,
    onPrimaryContainer = BotanicalGreenDark,
    secondary = AmberXP,
    onSecondary = Color.White,
    secondaryContainer = AmberXpBg,
    onSecondaryContainer = AmberXP,
    tertiary = CoralRed,
    onTertiary = Color.White,
    tertiaryContainer = CoralRedBg,
    onTertiaryContainer = CoralRed,
    background = WarmCreamBg,
    onBackground = CharcoalText,
    surface = FrostedWhite,
    onSurface = CharcoalText,
    surfaceVariant = SageMist,
    onSurfaceVariant = MutedSlate,
    surfaceContainerLowest = FrostedWhite,
    surfaceContainerLow = FrostedWhite,
    surfaceContainer = FrostedWhite,
    surfaceContainerHigh = FrostedWhite,
    surfaceContainerHighest = SageMist,
    outline = Color(0xFFB9C6BC),
    outlineVariant = HairlineBorder,
    error = CoralRed,
    onError = Color.White,
    errorContainer = CoralRedBg,
    onErrorContainer = CoralRed
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun UMbloomTheme(
    darkTheme: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BotanicalLightColorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
