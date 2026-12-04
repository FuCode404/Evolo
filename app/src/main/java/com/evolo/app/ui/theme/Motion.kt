package com.evolo.app.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp

object Motion {
    val Press = spring<Float>(dampingRatio = 0.6f, stiffness = 800f)
    val Standard = spring<Dp>(dampingRatio = 0.8f, stiffness = 400f)
    val Gentle = spring<IntOffset>(dampingRatio = 1f, stiffness = 200f)
    val Fade = tween<Float>(durationMillis = 200, easing = FastOutSlowInEasing)
    val FadeShort = tween<Float>(durationMillis = 120, easing = FastOutSlowInEasing)
}
