package com.umbloom.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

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
    outline = HairlineBorder,
    error = CoralRed,
    onError = Color.White,
    errorContainer = CoralRedBg,
    onErrorContainer = CoralRed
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
        content = content
    )
}
