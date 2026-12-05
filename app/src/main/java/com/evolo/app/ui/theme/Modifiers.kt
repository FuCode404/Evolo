package com.evolo.app.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

fun Modifier.pressScale(
    enabled: Boolean = true,
    role: Role? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    Modifier.pressScale(interactionSource).clickable(
        enabled = enabled,
        role = role,
        interactionSource = interactionSource,
        indication = null,
        onClick = onClick,
    )
}

fun Modifier.pressScale(interactionSource: MutableInteractionSource): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val motionEnabled = LocalMotionEnabled.current
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = if (motionEnabled) Motion.Press else snap(),
        label = "pressScale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun rememberPressScaleInteractionSource(): MutableInteractionSource = remember { MutableInteractionSource() }

@Composable
fun rememberHapticAction(onClick: () -> Unit): () -> Unit =
    rememberHapticAction(HapticFeedbackType.TextHandleMove, onClick)

@Composable
fun rememberHapticAction(type: HapticFeedbackType, onClick: () -> Unit): () -> Unit {
    val enabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    val action by rememberUpdatedState(onClick)
    return {
        if (enabled) haptic.performHapticFeedback(type)
        action()
    }
}
