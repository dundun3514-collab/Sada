package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = LapisDarkPrimary,
    onPrimary = LapisDarkOnPrimary,
    primaryContainer = LapisDarkPrimaryContainer,
    onPrimaryContainer = LapisDarkOnPrimaryContainer,
    secondary = TerracottaDarkSecondary,
    onSecondary = TerracottaDarkOnSecondary,
    secondaryContainer = TerracottaDarkSecondaryContainer,
    onSecondaryContainer = TerracottaDarkOnSecondaryContainer,
    tertiary = DesertGoldDarkTertiary,
    onTertiary = DesertGoldDarkOnTertiary,
    tertiaryContainer = DesertGoldDarkContainer,
    onTertiaryContainer = DesertGoldDarkOnTertiaryContainer,
    background = ObsidianBackground,
    onBackground = CrispOnDarkSurface,
    surface = MidnightSurface,
    onSurface = CrispOnDarkSurface,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = CoolOnDarkSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
)

private val LightColorScheme = lightColorScheme(
    primary = LapisPrimary,
    onPrimary = LapisOnPrimary,
    primaryContainer = LapisPrimaryContainer,
    onPrimaryContainer = LapisOnPrimaryContainer,
    secondary = TerracottaSecondary,
    onSecondary = TerracottaOnSecondary,
    secondaryContainer = TerracottaSecondaryContainer,
    onSecondaryContainer = TerracottaOnSecondaryContainer,
    tertiary = DesertGoldTertiary,
    onTertiary = DesertGoldOnTertiary,
    tertiaryContainer = DesertGoldContainer,
    onTertiaryContainer = DesertGoldOnTertiaryContainer,
    background = ParchmentBackground,
    onBackground = InkOnSurface,
    surface = AlabasterSurface,
    onSurface = InkOnSurface,
    surfaceVariant = SandSurfaceVariant,
    onSurfaceVariant = MutedOnSurfaceVariant,
    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant,
)

@Composable
fun SadaStudioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content,
    )
}
