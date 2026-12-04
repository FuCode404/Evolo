package com.evolo.app.ui.theme

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun CompletionMark(checked: Boolean, modifier: Modifier = Modifier) {
    val enabled = LocalMotionEnabled.current
    val ink = EvoloTheme.colors.ink
    val background = EvoloTheme.colors.background
    val secondary = EvoloTheme.colors.inkSecondary
    val fill = animateFloatAsState(if (checked) 1f else 0f, if (enabled) Motion.Fill else snap(), label = "completionFill")
    val check = remember { Animatable(if (checked) 1f else 0f) }
    LaunchedEffect(checked, enabled) {
        if (!checked || !enabled) check.snapTo(if (checked) 1f else 0f)
        else check.animateTo(1f, Motion.Check)
    }
    Canvas(modifier.size(28.dp)) {
        val radius = size.minDimension / 2 - 1.dp.toPx()
        drawCircle(secondary, radius, style = Stroke(1.dp.toPx()))
        drawCircle(ink, radius * fill.value.coerceIn(0f, 1f))
        val a = Offset(size.width * .28f, size.height * .51f)
        val b = Offset(size.width * .44f, size.height * .67f)
        val c = Offset(size.width * .73f, size.height * .35f)
        val progress = check.value
        val first = (progress * 2).coerceIn(0f, 1f)
        val second = (progress * 2 - 1).coerceIn(0f, 1f)
        val path = Path().apply {
            moveTo(a.x, a.y)
            lineTo(a.x + (b.x - a.x) * first, a.y + (b.y - a.y) * first)
            if (second > 0f) lineTo(b.x + (c.x - b.x) * second, b.y + (c.y - b.y) * second)
        }
        drawPath(path, background, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
fun RollingNumber(value: Int, style: TextStyle = MaterialTheme.typography.displayLarge) {
    val enabled = LocalMotionEnabled.current
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            if (enabled) {
                val direction = if (targetState >= initialState) 1 else -1
                (slideInVertically(Motion.Gentle) { direction * it } + fadeIn(Motion.FadeShort)) togetherWith
                    (slideOutVertically(Motion.Gentle) { -direction * it } + fadeOut(Motion.FadeShort))
            } else fadeIn(snap()) togetherWith fadeOut(snap())
        },
        label = "rollingNumber",
    ) { Text(it.toString(), style = style.copy(fontFeatureSettings = "tnum")) }
}

@Composable
fun ThinkingDots(description: String) {
    val enabled = LocalMotionEnabled.current
    val ink = EvoloTheme.colors.ink
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        repeat(3) { index ->
            val opacity = remember { Animatable(0.3f) }
            LaunchedEffect(enabled) {
                if (enabled) {
                    delay(index * Motion.DotDelayMillis)
                    while (true) {
                        opacity.animateTo(0.9f, Motion.Pulse)
                        opacity.animateTo(0.3f, Motion.Pulse)
                    }
                } else opacity.snapTo(0.6f)
            }
            Canvas(Modifier.size(8.dp).graphicsLayer { alpha = opacity.value }) { drawCircle(ink) }
        }
    }
}

fun Modifier.enterQuietly(): Modifier = composed {
    val enabled = LocalMotionEnabled.current
    val progress = remember { Animatable(if (enabled) 0f else 1f) }
    LaunchedEffect(enabled) {
        if (enabled) progress.animateTo(1f, Motion.Fade) else progress.snapTo(1f)
    }
    graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * Motion.BubbleOffsetDp.dp.toPx()
    }
}
