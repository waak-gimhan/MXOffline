package com.mxoffline.player.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import com.mxoffline.player.core.model.ThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = MxBluePrimary,
    onPrimary = DarkBackground,
    primaryContainer = MxBlueDark,
    onPrimaryContainer = DarkOnBackground,
    secondary = MxCyanAccent,
    onSecondary = DarkBackground,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnBackground,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    error = ErrorRed,
)

private val LightColorScheme = lightColorScheme(
    primary = MxBlueDark,
    onPrimary = LightSurface,
    primaryContainer = MxBlueLight,
    onPrimaryContainer = LightOnBackground,
    secondary = MxBluePrimary,
    onSecondary = LightSurface,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnBackground,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    error = ErrorRed,
)

@Composable
fun MxOfflineTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    MaterialTheme(
        colorScheme = if (useDark) DarkColorScheme else LightColorScheme,
        typography = MxTypography,
        content = content,
    )
}
