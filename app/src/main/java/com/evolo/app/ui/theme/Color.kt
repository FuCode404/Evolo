package com.evolo.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class EvoloColors(
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val ink: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    val line: Color,
)

internal val DarkEvoloColors = EvoloColors(
    background = Color(0xFF0B0B0B),
    surface = Color(0xFF141414),
    surfaceHigh = Color(0xFF1C1C1C),
    ink = Color(0xFFEFEBE3),
    inkSecondary = Color(0x99EFEBE3),
    inkTertiary = Color(0x4DEFEBE3),
    line = Color(0x1FEFEBE3),
)

internal val LightEvoloColors = EvoloColors(
    background = Color(0xFFEFEBE3),
    surface = Color(0xFFE6E1D8),
    surfaceHigh = Color(0xFFDDD8CE),
    ink = Color(0xFF0B0B0B),
    inkSecondary = Color(0x990B0B0B),
    inkTertiary = Color(0x4D0B0B0B),
    line = Color(0x1F0B0B0B),
)

val LocalEvoloColors = staticCompositionLocalOf { DarkEvoloColors }
