package com.evolo.app.ui.theme

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp

object Motion {
    val Press = spring<Float>(dampingRatio = 0.6f, stiffness = 800f)
    val Standard = standardSpec<Dp>()
    val Gentle = gentleSpec<IntOffset>()
    val Fade = tween<Float>(durationMillis = 200, easing = FastOutSlowInEasing)
    val FadeShort = tween<Float>(durationMillis = 120, easing = FastOutSlowInEasing)
    val Fill = spring<Float>(dampingRatio = 0.8f, stiffness = 400f)
    val Check = tween<Float>(durationMillis = 180, easing = FastOutSlowInEasing)
    val Pulse = tween<Float>(durationMillis = 600, easing = FastOutSlowInEasing)
    const val DotDelayMillis = 140L
    const val BubbleOffsetDp = 8

    fun <T> standardSpec(): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = 400f)
    fun <T> gentleSpec(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 200f)
    fun <T> fadeSpec(): TweenSpec<T> = tween(durationMillis = 120, easing = FastOutSlowInEasing)
}

val LocalMotionEnabled = staticCompositionLocalOf { true }
val LocalHapticsEnabled = staticCompositionLocalOf { true }

@Composable
fun MotionSettingsProvider(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var enabled by remember(context) { mutableStateOf(readAnimatorScale(context.contentResolver)) }
    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                enabled = readAnimatorScale(context.contentResolver)
            }
        }
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        context.contentResolver.registerContentObserver(uri, false, observer)
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }
    CompositionLocalProvider(LocalMotionEnabled provides enabled, content = content)
}

private fun readAnimatorScale(contentResolver: android.content.ContentResolver): Boolean =
    runCatching { Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
        .getOrDefault(true)
