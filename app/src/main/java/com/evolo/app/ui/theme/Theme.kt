package com.evolo.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

object EvoloTheme {
    val colors: EvoloColors
        @Composable get() = LocalEvoloColors.current

    val typography: EvoloTypographyTokens
        get() = EvoloTypographyTokens
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun EvoloTheme(
    darkTheme: Boolean = true,
    hapticsEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkEvoloColors else LightEvoloColors
    val colorScheme = (if (darkTheme) darkColorScheme() else lightColorScheme()).copy(
            primary = colors.ink,
            onPrimary = colors.background,
            primaryContainer = colors.surfaceHigh,
            onPrimaryContainer = colors.ink,
            inversePrimary = colors.background,
            secondary = colors.inkSecondary,
            onSecondary = colors.background,
            secondaryContainer = colors.surfaceHigh,
            onSecondaryContainer = colors.ink,
            tertiary = colors.ink,
            onTertiary = colors.background,
            tertiaryContainer = colors.surfaceHigh,
            onTertiaryContainer = colors.ink,
            background = colors.background,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceVariant = colors.surfaceHigh,
            onSurfaceVariant = colors.inkSecondary,
            surfaceTint = colors.ink,
            inverseSurface = colors.ink,
            inverseOnSurface = colors.background,
            surfaceBright = colors.surfaceHigh,
            surfaceDim = colors.background,
            surfaceContainerLowest = colors.background,
            surfaceContainerLow = colors.surface,
            surfaceContainer = colors.surface,
            surfaceContainerHigh = colors.surfaceHigh,
            surfaceContainerHighest = colors.surfaceHigh,
            outline = colors.line,
            outlineVariant = colors.line,
            scrim = DarkEvoloColors.background,
            error = colors.ink,
            onError = colors.background,
            errorContainer = colors.surfaceHigh,
            onErrorContainer = colors.ink,
        )

    CompositionLocalProvider(
        LocalEvoloColors provides colors,
        LocalRippleConfiguration provides null,
        LocalHapticsEnabled provides hapticsEnabled,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = EvoloTypography,
            shapes = EvoloShapes,
            content = content,
        )
    }
}
