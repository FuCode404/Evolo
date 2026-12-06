package com.evolo.app.ui.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

@Composable
fun screenContentPadding(): PaddingValues {
    val density = LocalDensity.current
    val statusTop = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
    return PaddingValues(
        start = EvoloSpacing.xl,
        top = statusTop + EvoloSpacing.lg,
        end = EvoloSpacing.xl,
        bottom = EvoloSpacing.xxl,
    )
}
