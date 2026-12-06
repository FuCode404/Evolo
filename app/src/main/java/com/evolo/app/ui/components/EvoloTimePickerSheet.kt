package com.evolo.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.evolo.app.R
import com.evolo.app.ui.theme.EvoloSpacing
import com.evolo.app.ui.theme.EvoloTheme
import com.evolo.app.ui.theme.LocalMotionEnabled
import com.evolo.app.ui.theme.Motion
import com.evolo.app.ui.theme.rememberHapticAction
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun EvoloTimePickerSheet(
    initial: String?,
    onConfirm: (String) -> Unit,
    onClear: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val initialIndices = remember(initial) { TimePickerValues.fromTime(initial) }
    var hour by rememberSaveable(initial) { mutableIntStateOf(initialIndices.hour) }
    var minute by rememberSaveable(initial) { mutableIntStateOf(initialIndices.minute) }
    val hours = rememberLazyListState(initialFirstVisibleItemIndex = TimePickerValues.initialHourIndex(hour))
    val minutes = rememberLazyListState(initialFirstVisibleItemIndex = minute)
    val motionEnabled = LocalMotionEnabled.current
    val scope = rememberCoroutineScope()
    val settled by remember { derivedStateOf { !hours.isScrollInProgress && !minutes.isScrollInProgress } }
    val scrollJob = remember { arrayOfNulls<Job>(1) }
    val suppressWheelTicks = remember { mutableStateOf(false) }
    val hapticSelect = rememberHapticAction {}

    fun selectTime(value: String) {
        val target = TimePickerValues.fromTime(value)
        val changed = target != TimeWheelIndices(hour, minute)
        scrollJob[0]?.cancel()
        suppressWheelTicks.value = true
        scrollJob[0] = scope.launch {
            coroutineScope {
                launch { hours.scrollToWheelItem(TimePickerValues.nearestHourIndex(target.hour, hours.centeredIndex() ?: hours.firstVisibleItemIndex), motionEnabled) }
                launch { minutes.scrollToWheelItem(target.minute, motionEnabled) }
            }
            suppressWheelTicks.value = false
            if (changed) hapticSelect()
        }
    }

    // Keep the repeated hour list away from its physical edges without changing the selected hour.
    LaunchedEffect(hours) {
        snapshotFlow { hours.isScrollInProgress }.filter { !it }.collect {
            val index = hours.centeredIndex() ?: return@collect
            if (index < TimePickerValues.HourCount || index >= TimePickerValues.RepeatedHourCount - TimePickerValues.HourCount) {
                hours.scrollToItem(TimePickerValues.initialHourIndex(TimePickerValues.hourAt(index)))
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = EvoloTheme.colors.surface,
        contentColor = EvoloTheme.colors.ink,
        tonalElevation = 0.dp,
        scrimColor = EvoloTheme.colors.ink.copy(alpha = 0.32f),
        dragHandle = {
            Box(Modifier.fillMaxWidth().height(32.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(32.dp, 4.dp).background(EvoloTheme.colors.line, CircleShape))
            }
        },
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = EvoloSpacing.xl, end = EvoloSpacing.xl, bottom = EvoloSpacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(EvoloSpacing.lg),
        ) {
            Text(stringResource(R.string.task_reminder), style = EvoloTheme.typography.title, modifier = Modifier.align(Alignment.Start))
            RollingTime(TimePickerValues.toTime(TimeWheelIndices(hour, minute)), motionEnabled)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.md)) {
                TimeWheel(
                    state = hours, count = TimePickerValues.RepeatedHourCount,
                    valueCount = TimePickerValues.HourCount, selectedValue = hour,
                    label = stringResource(R.string.time_picker_hours),
                    valueLabel = TimePickerValues.hourLabel(hour),
                    motionEnabled = motionEnabled, modifier = Modifier.weight(1f),
                    valueAt = TimePickerValues::hourAt, labelAt = TimePickerValues::hourLabel,
                    indexForValue = { TimePickerValues.nearestHourIndex(it, hours.centeredIndex() ?: hours.firstVisibleItemIndex) },
                    externalSuppressTicks = suppressWheelTicks,
                    onSelected = { hour = it },
                )
                Text(":", style = EvoloTheme.typography.title, color = EvoloTheme.colors.inkSecondary)
                TimeWheel(
                    state = minutes, count = TimePickerValues.MinuteCount,
                    valueCount = TimePickerValues.MinuteCount, selectedValue = minute,
                    label = stringResource(R.string.time_picker_minutes),
                    valueLabel = TimePickerValues.minuteLabel(minute),
                    motionEnabled = motionEnabled, modifier = Modifier.weight(1f),
                    valueAt = { it }, labelAt = TimePickerValues::minuteLabel,
                    indexForValue = { it }, externalSuppressTicks = suppressWheelTicks, onSelected = { minute = it },
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.xs)) {
                listOf("07:00", "12:30", "21:30", "22:30").forEach { time ->
                    EvoloSecondaryButton(time, { selectTime(time) }, modifier = Modifier.weight(1f))
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.sm)) {
                if (onClear != null) EvoloTextButton(stringResource(R.string.clear), onClear)
                EvoloPrimaryButton(
                    stringResource(R.string.confirm),
                    {
                        onConfirm(TimePickerValues.toTime(TimeWheelIndices(
                            hours.centeredIndex()?.let(TimePickerValues::hourAt) ?: hour,
                            minutes.centeredIndex() ?: minute,
                        )))
                    },
                    enabled = settled, modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun TimeWheel(
    state: LazyListState,
    count: Int,
    valueCount: Int,
    selectedValue: Int,
    label: String,
    valueLabel: String,
    motionEnabled: Boolean,
    modifier: Modifier,
    valueAt: (Int) -> Int,
    labelAt: (Int) -> String,
    indexForValue: (Int) -> Int,
    externalSuppressTicks: MutableState<Boolean>,
    onSelected: (Int) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val snapFling = rememberSnapFlingBehavior(state, snapPosition = SnapPosition.Center)
    val immediateFling = remember(state) {
        object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                val info = state.layoutInfo
                val center = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                val closest = info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2f - center) }
                closest?.let { scrollBy(it.offset + it.size / 2f - center) }
                return 0f
            }
        }
    }
    val tick by rememberUpdatedState(rememberHapticAction {})
    val select by rememberUpdatedState(onSelected)
    val getValue by rememberUpdatedState(valueAt)
    val scrollJob = remember { arrayOfNulls<Job>(1) }
    val currentValue by rememberUpdatedState(selectedValue)
    var internalSuppressTicks by remember { mutableStateOf(false) }
    var scrollGeneration by remember { mutableIntStateOf(0) }
    val decreaseLabel = stringResource(R.string.time_picker_decrease, label)
    val increaseLabel = stringResource(R.string.time_picker_increase, label)
    fun scrollTo(index: Int) {
        val targetValue = getValue(index)
        val oldValue = state.centeredIndex()?.let(getValue) ?: currentValue
        scrollGeneration += 1
        val generation = scrollGeneration
        scrollJob[0]?.cancel()
        internalSuppressTicks = true
        scrollJob[0] = scope.launch {
            var completed = false
            try {
                state.scrollToWheelItem(index.coerceIn(0, count - 1), motionEnabled)
                completed = true
            } finally {
                if (generation == scrollGeneration) {
                    internalSuppressTicks = false
                    if (completed && !externalSuppressTicks.value && oldValue != targetValue) tick()
                }
            }
        }
    }
    LaunchedEffect(state) {
        var firstValue = true
        snapshotFlow { state.centeredIndex()?.let(getValue) }.filterNotNull().distinctUntilChanged().collect { value ->
            select(value)
            if (!firstValue && !externalSuppressTicks.value && !internalSuppressTicks) tick()
            firstValue = false
        }
    }
    Box(
        modifier.height(240.dp).clearAndSetSemantics {
            contentDescription = label
            stateDescription = valueLabel
            progressBarRangeInfo = ProgressBarRangeInfo(selectedValue.toFloat(), 0f..(valueCount - 1).toFloat(), valueCount - 2)
            setProgress { value ->
                scrollTo(indexForValue(value.roundToInt().coerceIn(0, valueCount - 1)))
                true
            }
            customActions = listOf(
                CustomAccessibilityAction(decreaseLabel) {
                    scrollTo((state.centeredIndex() ?: state.firstVisibleItemIndex) - 1)
                    true
                },
                CustomAccessibilityAction(increaseLabel) {
                    scrollTo((state.centeredIndex() ?: state.firstVisibleItemIndex) + 1)
                    true
                },
            )
        },
    ) {
        Box(Modifier.align(Alignment.Center).fillMaxWidth().height(48.dp).background(EvoloTheme.colors.surfaceHigh, RoundedCornerShape(14.dp)))
        LazyColumn(
            state = state, modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 96.dp),
            flingBehavior = if (motionEnabled) snapFling else immediateFling,
        ) {
            items(count, key = { it }) { index ->
                val interaction = remember { MutableInteractionSource() }
                Box(
                    Modifier.fillMaxWidth().height(48.dp)
                        .graphicsLayer {
                            val info = state.layoutInfo
                            val item = info.visibleItemsInfo.firstOrNull { it.index == index }
                            val center = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                            val distance = item?.let { abs(it.offset + it.size / 2f - center) / it.size }?.coerceIn(0f, 2f) ?: 2f
                            alpha = if (distance <= 1f) 1f - 0.4f * distance else 0.6f - 0.3f * (distance - 1f)
                            val scale = if (motionEnabled) 1f - 0.1f * distance else 1f
                            scaleX = scale
                            scaleY = scale
                        }
                        .clickable(interactionSource = interaction, indication = null) { scrollTo(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(labelAt(index), style = EvoloTheme.typography.title.copy(fontFeatureSettings = "tnum"), color = EvoloTheme.colors.ink)
                }
            }
        }
    }
}

private fun LazyListState.centeredIndex(): Int? {
    val info = layoutInfo
    val center = (info.viewportStartOffset + info.viewportEndOffset) / 2f
    return info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2f - center) }?.index
}

private suspend fun LazyListState.scrollToWheelItem(index: Int, motionEnabled: Boolean) {
    val info = layoutInfo
    val anchor = info.visibleItemsInfo.firstOrNull { it.index == centeredIndex() }
    if (!motionEnabled || anchor == null) {
        scrollToItem(index)
        return
    }
    val center = (info.viewportStartOffset + info.viewportEndOffset) / 2f
    val distance = (index - anchor.index) * anchor.size + anchor.offset + anchor.size / 2f - center
    scroll {
        var previous = 0f
        animate(0f, distance, animationSpec = Motion.standardSpec()) { value, _ ->
            scrollBy(value - previous)
            previous = value
        }
    }
    scrollToItem(index)
}

@Composable
private fun RollingTime(time: String, motionEnabled: Boolean) {
    Row(Modifier.clearAndSetSemantics { contentDescription = time }) {
        time.forEachIndexed { index, char ->
            AnimatedContent(
                targetState = char,
                transitionSpec = {
                    (slideInVertically(if (motionEnabled) Motion.gentleSpec() else snap()) { it / 2 } + fadeIn(if (motionEnabled) Motion.Fade else snap())) togetherWith
                        (slideOutVertically(if (motionEnabled) Motion.gentleSpec() else snap()) { -it / 2 } + fadeOut(if (motionEnabled) Motion.Fade else snap()))
                },
                label = "timeDigit$index",
            ) { digit -> Text(digit.toString(), style = EvoloTheme.typography.display.copy(fontFeatureSettings = "tnum"), color = EvoloTheme.colors.ink) }
        }
    }
}
