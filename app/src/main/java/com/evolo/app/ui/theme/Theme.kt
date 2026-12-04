package com.evolo.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

object EvoloTheme {
    val colors: EvoloColors
        @Composable get() = LocalEvoloColors.current
}

@Composable
fun EvoloTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkEvoloColors else LightEvoloColors
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.ink,
            onPrimary = colors.background,
            secondary = colors.inkSecondary,
            onSecondary = colors.background,
            background = colors.background,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceVariant = colors.surfaceHigh,
            onSurfaceVariant = colors.inkSecondary,
            outline = colors.line,
            error = colors.ink,
        )
    } else {
        lightColorScheme(
            primary = colors.ink,
            onPrimary = colors.background,
            secondary = colors.inkSecondary,
            onSecondary = colors.background,
            background = colors.background,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceVariant = colors.surfaceHigh,
            onSurfaceVariant = colors.inkSecondary,
            outline = colors.line,
            error = colors.ink,
        )
    }

    CompositionLocalProvider(LocalEvoloColors provides colors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = EvoloTypography,
            shapes = EvoloShapes,
            content = content,
        )
    }
}
