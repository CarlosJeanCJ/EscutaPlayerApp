package com.carlos_jean.escutaplayerapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = SpotifyGreen,
    onPrimary = Color.Black,
    secondary = Color.White,
    onSecondary = Color.Black,
    background = DarkBg,
    onBackground = Color.White,
    surface = DarkBg,
    onSurface = Color.White,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceHigh,
    outline = DarkTextSecondary
)

private val LightColorScheme = lightColorScheme(
    primary = SpotifyGreen,
    onPrimary = Color.Black,
    secondary = Ink,
    onSecondary = Color.White,
    background = LightBg,
    onBackground = Ink,
    surface = LightBg,
    onSurface = Ink,
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceHigh,
    outline = LightTextSecondary
)

@Composable
fun EscutaPlayerAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content
    )
}