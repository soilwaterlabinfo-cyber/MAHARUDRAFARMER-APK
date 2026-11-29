package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = BrightMint,
    onPrimary = DeepCanopy,
    primaryContainer = SoftMintContainer,
    onPrimaryContainer = SageContainer,
    secondary = HarvestAmber,
    onSecondary = DeepGoldText,
    secondaryContainer = Color(0xFF4A3409),
    onSecondaryContainer = WarmGoldContainer,
    tertiary = Terracotta,
    onTertiary = Color.White,
    background = DarkCanopyBg,
    onBackground = CreamInk,
    surface = DarkSurfaceCard,
    onSurface = CreamInk,
    surfaceVariant = DarkElevatedCard,
    onSurfaceVariant = MutedSageInk,
    outline = DarkOutline
)

private val LightColorScheme = lightColorScheme(
    primary = ForestEmerald,
    onPrimary = Color.White,
    primaryContainer = SageContainer,
    onPrimaryContainer = DeepCanopy,
    secondary = HarvestGold,
    onSecondary = Color.White,
    secondaryContainer = WarmGoldContainer,
    onSecondaryContainer = DeepGoldText,
    tertiary = Terracotta,
    onTertiary = Color.White,
    tertiaryContainer = TerracottaContainer,
    onTertiaryContainer = DeepGoldText,
    background = WarmParchment,
    onBackground = InkCharcoal,
    surface = CrispWhite,
    onSurface = InkCharcoal,
    surfaceVariant = SoftSageSurface,
    onSurfaceVariant = MutedMoss,
    outline = StoneBorder
)

@Composable
fun MaharudraFpoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content
    )
}
