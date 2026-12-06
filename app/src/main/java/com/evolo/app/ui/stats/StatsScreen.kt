package com.evolo.app.ui.stats

import android.graphics.Paint
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.evolo.app.R
import com.evolo.app.data.repo.StatsChartPoint
import com.evolo.app.data.repo.StatsDayTask
import com.evolo.app.data.repo.TaskCompletionRate
import com.evolo.app.data.db.CheckInStatus
import com.evolo.app.domain.review.DayStats
import com.evolo.app.ui.theme.CompletionMark
import com.evolo.app.ui.theme.EvoloTheme
import com.evolo.app.ui.theme.EvoloSpacing
import com.evolo.app.ui.components.EvoloPageHeader
import com.evolo.app.ui.theme.LocalMotionEnabled
import com.evolo.app.ui.theme.Motion
import com.evolo.app.ui.theme.screenContentPadding
import com.evolo.app.ui.theme.RollingNumber
import com.evolo.app.ui.theme.rememberHapticAction
import com.evolo.app.ui.theme.rememberPressScaleInteractionSource
import com.evolo.app.ui.theme.pressScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import java.time.LocalDate

private val StatsRange.labelResource: Int
    get() = when (this) {
        StatsRange.WEEK -> R.string.stats_range_week
        StatsRange.MONTH -> R.string.stats_range_month
        StatsRange.YEAR -> R.string.stats_range_year
    }

@Composable
fun StatsScreen(
    onOpenReview: (Long) -> Unit,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val motionEnabled = LocalMotionEnabled.current
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    val snapshot = state.snapshot
    val loadingDescription = stringResource(R.string.stats_loading)
    LazyColumn(
        modifier = Modifier.fillMaxSize().semantics {
            if (snapshot == null && state.isLoading) stateDescription = loadingDescription
        },
        contentPadding = screenContentPadding(),
        verticalArrangement = Arrangement.spacedBy(EvoloSpacing.section),
    ) {
        item {
            StatsTopBar(
                hasUnviewedReview = snapshot?.hasUnviewedPreviousWeekReview == true,
                onOpenReview = {
                    val week = snapshot?.previousWeekStartEpochDay ?: return@StatsTopBar
                    viewModel.markPreviousWeekReviewViewed()
                    onOpenReview(week)
                },
            )
        }
        if (snapshot == null) {
            if (state.hasError) {
                item {
                    val interaction = rememberPressScaleInteractionSource()
                    Text(
                        text = stringResource(R.string.stats_retry),
                        modifier = Modifier.pressScale(interaction).clickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = viewModel::refresh,
                        ),
                        style = EvoloTheme.typography.body,
                        color = EvoloTheme.colors.inkSecondary,
                    )
                }
            } else {
                item { StatsLoadingSkeleton(motionEnabled) }
                item { StatsLoadingSkeleton(motionEnabled, chart = true) }
                item { StatsLoadingSkeleton(motionEnabled, heatmap = true) }
            }
        } else {
            item {
                StatsOverview(
                    completionRate = snapshot.weeklyCompletionRate,
                    streak = snapshot.currentStreak,
                    points = snapshot.cumulativePoints,
                )
            }
            item {
                Section(title = stringResource(R.string.stats_completion_rate)) {
                    ChartRangeSelector(state.range, viewModel::setRange)
                    Spacer(Modifier.height(EvoloSpacing.lg))
                    val points = state.chartPoints
                    CompletionChart(
                        points = points,
                        range = state.range,
                        selectedEpochDay = state.selectedEpochDay,
                        selectedUnit = state.selectionUnit,
                        todayEpochDay = snapshot.todayEpochDay,
                        motionEnabled = motionEnabled,
                        onSelect = viewModel::selectChartPoint,
                    )
                }
            }
            item {
                Section(title = stringResource(R.string.stats_heatmap)) {
                    Heatmap(
                        days = snapshot.heatmapDays,
                        todayEpochDay = snapshot.todayEpochDay,
                        selectedEpochDay = state.heatmapSelectedEpochDay,
                        motionEnabled = motionEnabled,
                        onSelect = viewModel::selectDay,
                    )
                }
            }
            item {
                SelectionDetails(state, motionEnabled)
            }
            item {
                Section(title = stringResource(R.string.stats_task_rates)) {
                    TaskRateList(state.taskCompletionRates)
                }
            }
        }
    }
}

@Composable
private fun StatsTopBar(hasUnviewedReview: Boolean, onOpenReview: () -> Unit) {
    EvoloPageHeader(stringResource(R.string.stats_title)) {
            val interaction = rememberPressScaleInteractionSource()
            Row(
                modifier = Modifier
                    .height(48.dp)
                    .pressScale(interaction)
                    .clickable(interactionSource = interaction, indication = null, onClick = onOpenReview)
                    .padding(horizontal = EvoloSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.sm),
            ) {
                Text(stringResource(R.string.stats_review_last_week), style = EvoloTheme.typography.body, color = EvoloTheme.colors.ink)
                if (hasUnviewedReview) Box(Modifier.size(6.dp).background(EvoloTheme.colors.ink, CircleShape))
            }
    }
}

@Composable
private fun StatsOverview(completionRate: Float?, streak: Int, points: Int) {
    val values = listOf(completionRate?.let { "${(it * 100).toInt()}%" } ?: "—", stringResource(R.string.streak_days_count, streak), "$points")
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val display = EvoloTheme.typography.display.copy(fontFeatureSettings = "tnum")
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    val availableWidth = with(density) { ((maxWidth - EvoloSpacing.md * 2) / 3).toPx() }
    val measuredWidth = values.maxOf { value -> value.sumOf { char -> measurer.measure(AnnotatedString(char.toString()), display, softWrap = false).size.width } }.coerceAtLeast(1)
    val style = display.copy(fontSize = display.fontSize * (availableWidth / measuredWidth).coerceIn(0.1f, 1f))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.md)) {
        OverviewValue(
            modifier = Modifier.weight(1f),
            label = stringResource(R.string.stats_this_week),
            value = values[0], style = style,
        )
        OverviewValue(Modifier.weight(1f), stringResource(R.string.streak_label), values[1], style)
        OverviewValue(Modifier.weight(1f), stringResource(R.string.stats_total_points), values[2], style)
    }
    }
}

@Composable
private fun OverviewValue(modifier: Modifier, label: String, value: String, style: TextStyle) {
    Column(modifier.clipToBounds(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(EvoloSpacing.sm)) {
        Text(label, style = EvoloTheme.typography.caption, color = EvoloTheme.colors.inkSecondary, maxLines = 1, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { RollingDigits(value, style) }
    }
}

@Composable
private fun RollingDigits(value: String, style: TextStyle) {
    val enabled = LocalMotionEnabled.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        value.forEachIndexed { index, char ->
            key(index) {
                androidx.compose.animation.AnimatedContent(
                    targetState = char,
                    transitionSpec = {
                        if (enabled && targetState.isDigit() && initialState.isDigit()) {
                            (slideInVertically(Motion.gentleSpec<IntOffset>()) { it / 2 } + fadeIn(Motion.FadeShort)) togetherWith
                                (slideOutVertically(Motion.gentleSpec<IntOffset>()) { -it / 2 } + fadeOut(Motion.FadeShort))
                        } else fadeIn(if (enabled) Motion.Fade else snap()) togetherWith fadeOut(if (enabled) Motion.Fade else snap())
                    },
                    label = "statsRollingDigit",
                ) { digit ->
                    Text(
                        digit.toString(),
                        style = style,
                        color = EvoloTheme.colors.ink,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(title, style = EvoloTheme.typography.headline, color = EvoloTheme.colors.ink)
        Spacer(Modifier.height(EvoloSpacing.lg))
        content()
    }
}

@Composable
private fun ChartRangeSelector(selected: StatsRange, onSelect: (StatsRange) -> Unit) {
    val motionEnabled = LocalMotionEnabled.current
    val shape = RoundedCornerShape(24.dp)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(EvoloTheme.colors.surface)
            .border(1.dp, EvoloTheme.colors.line, shape)
            .padding(3.dp),
    ) {
        val itemWidth = maxWidth / 3
        val targetOffset = itemWidth * selected.ordinal
        val indicatorOffset by animateDpAsState(
            targetValue = targetOffset,
            animationSpec = if (motionEnabled) Motion.standardSpec() else snap(),
            label = "statsRangeIndicator",
        )
        Box(
            Modifier
                .offset(x = indicatorOffset)
                .width(itemWidth)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(EvoloTheme.colors.ink),
        )
        Row(Modifier.fillMaxSize()) {
            StatsRange.entries.forEach { range ->
                val isSelected = selected == range
                val labelColor by animateColorAsState(
                    targetValue = if (isSelected) EvoloTheme.colors.background else EvoloTheme.colors.inkSecondary,
                    animationSpec = if (motionEnabled) Motion.standardSpec() else snap(),
                    label = "statsRangeColor",
                )
                val hapticSelect = rememberHapticAction(
                    onClick = { onSelect(range) },
                    type = HapticFeedbackType.SegmentTick,
                )
                val interaction = rememberPressScaleInteractionSource()
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pressScale(interaction)
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            interactionSource = interaction,
                            indication = null,
                            onClick = hapticSelect,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(range.labelResource),
                        style = EvoloTheme.typography.body,
                        color = labelColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompletionChart(
    points: List<StatsChartPoint>,
    range: StatsRange,
    selectedEpochDay: Long?,
    selectedUnit: StatsSelectionUnit,
    todayEpochDay: Long,
    motionEnabled: Boolean,
    onSelect: (StatsChartPoint) -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val ink = EvoloTheme.colors.ink
    val line = EvoloTheme.colors.line
    val inkSecondary = EvoloTheme.colors.inkSecondary
    val animations = remember { List(30) { ChartSlotAnimation() } }
    var renderedPoints by remember { mutableStateOf(points) }
    var visibleSlotCount by remember { mutableIntStateOf(points.size) }
    val selectedIndex = points.indexOfFirst { point ->
        if (selectedEpochDay == null) false
        else if (selectedUnit == StatsSelectionUnit.MONTH && range == StatsRange.YEAR) {
            LocalDate.ofEpochDay(point.periodStartEpochDay).withDayOfMonth(1).toEpochDay() ==
                LocalDate.ofEpochDay(selectedEpochDay).withDayOfMonth(1).toEpochDay()
        } else point.periodStartEpochDay == selectedEpochDay
    }
    LaunchedEffect(points, selectedIndex, motionEnabled) {
        val previousPoints = renderedPoints
        val previousCount = visibleSlotCount
        if (points.size > previousPoints.size) {
            for (index in previousPoints.size until points.size) {
                animations[index].height.snapTo(0f)
                animations[index].alpha.snapTo(0f)
                animations[index].scale.snapTo(1f)
            }
        }
        if (points.size < previousCount) visibleSlotCount = previousCount
        renderedPoints = points + if (points.size < previousCount) previousPoints.drop(points.size) else emptyList()
        coroutineScope {
            val jobs = mutableListOf<kotlinx.coroutines.Job>()
            points.indices.forEach { index ->
                jobs += launch {
                    val point = points[index]
                    val targetHeight = point.completionRate ?: 0f
                    val targetAlpha = if (point.completionRate == null) 0.12f else 1f
                    val targetScale = if (index == selectedIndex) 1.05f else 1f
                    coroutineScope {
                        launch {
                            if (motionEnabled) animations[index].height.animateTo(targetHeight, Motion.standardSpec())
                            else animations[index].height.snapTo(targetHeight)
                        }
                        launch {
                            if (motionEnabled) animations[index].alpha.animateTo(targetAlpha, Motion.Fade)
                            else animations[index].alpha.snapTo(targetAlpha)
                        }
                        launch {
                            if (motionEnabled) animations[index].scale.animateTo(targetScale, Motion.standardSpec())
                            else animations[index].scale.snapTo(targetScale)
                        }
                    }
                }
            }
            for (index in points.size until previousCount) {
                jobs += launch {
                    if (motionEnabled) animations[index].alpha.animateTo(0f, Motion.Fade)
                    else animations[index].alpha.snapTo(0f)
                }
            }
            jobs.joinAll()
        }
        renderedPoints = points
        visibleSlotCount = points.size
    }
    val rangeLabel = stringResource(range.labelResource)
    val chartDescription = stringResource(R.string.stats_chart_description, rangeLabel)
    val hapticSelect = rememberHapticAction(
        onClick = {},
        type = HapticFeedbackType.SegmentTick,
    )
    val selectLatest by rememberUpdatedState(onSelect)
    val axisLabels = remember(points, range, todayEpochDay, context) {
        points.mapIndexed { index, point ->
            val date = LocalDate.ofEpochDay(point.periodStartEpochDay)
            when (range) {
                StatsRange.WEEK -> when (date.dayOfWeek.value) {
                    1 -> context.getString(R.string.week_mon)
                    2 -> context.getString(R.string.week_tue)
                    3 -> context.getString(R.string.week_wed)
                    4 -> context.getString(R.string.week_thu)
                    5 -> context.getString(R.string.week_fri)
                    6 -> context.getString(R.string.week_sat)
                    else -> context.getString(R.string.week_sun)
                }
                StatsRange.MONTH -> if (index % 5 == 0 || index == points.lastIndex) "${date.dayOfMonth}" else ""
                StatsRange.YEAR -> "${date.monthValue}"
            }
        }
    }
    val accessibilityActions = points.mapIndexed { index, point ->
        val date = LocalDate.ofEpochDay(point.periodStartEpochDay)
        val label = when (range) {
            StatsRange.WEEK, StatsRange.MONTH -> context.getString(R.string.stats_accessible_day, date.monthValue, date.dayOfMonth)
            StatsRange.YEAR -> context.getString(R.string.stats_accessible_month, date.year, date.monthValue)
        }
        CustomAccessibilityAction(
            label = if (point.completionRate == null) label else "$label ${(point.completionRate * 100).toInt()}%",
            action = {
                hapticSelect()
                selectLatest(point)
                true
            },
        )
    }
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(188.dp)) {
        val minimumSlot = when (range) {
            StatsRange.WEEK -> 24.dp
            StatsRange.MONTH -> 20.dp
            StatsRange.YEAR -> 20.dp
        }
        val layoutCount = maxOf(points.size, visibleSlotCount)
        val chartWidth = maxOf(maxWidth, minimumSlot * layoutCount)
        val scrollState = remember(range, maxWidth, points.size) {
            ScrollState(with(density) { (chartWidth - maxWidth).coerceAtLeast(0.dp).toPx().roundToInt() })
        }
        Canvas(
            modifier = Modifier
                .horizontalScroll(scrollState)
                .width(chartWidth)
                .height(188.dp)
                .pointerInput(points, range, layoutCount) {
                    detectTapGestures { tap ->
                        val left = with(density) { 38.dp.toPx() }
                        val right = with(density) { 6.dp.toPx() }
                        val graphWidth = size.width - left - right
                        if (tap.x >= left && tap.x <= size.width - right) {
                            val index = ((tap.x - left) / (graphWidth / layoutCount)).toInt()
                            if (index in points.indices) {
                                hapticSelect()
                                selectLatest(points[index])
                            }
                        }
                    }
                }
                .semantics {
                    contentDescription = chartDescription
                    collectionInfo = CollectionInfo(rowCount = 1, columnCount = points.size)
                    customActions = accessibilityActions
                },
        ) {
        val left = 38.dp.toPx()
        val right = 6.dp.toPx()
        val top = 8.dp.toPx()
        val labelHeight = 22.dp.toPx()
        val bottom = size.height - labelHeight
        val plotHeight = bottom - top
        val graphWidth = size.width - left - right
        val slot = graphWidth / visibleSlotCount.coerceAtLeast(1)
        val barWidth = minOf(12.dp.toPx(), slot * 0.58f)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkSecondary.toArgb()
            textSize = with(density) { EvoloTheme.typography.caption.fontSize.toPx() }
            textAlign = Paint.Align.CENTER
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.NORMAL)
        }
        val yPaint = Paint(textPaint).apply { textAlign = Paint.Align.LEFT }
        listOf(1f, 0.5f, 0f).forEach { ratio ->
            val y = top + (1f - ratio) * plotHeight
            drawLine(line, Offset(left, y), Offset(size.width - right, y), 1.dp.toPx())
            val label = "${(ratio * 100).toInt()}%"
            drawContext.canvas.nativeCanvas.drawText(label, 0f, y + textPaint.textSize * 0.35f, yPaint)
        }
        renderedPoints.take(visibleSlotCount).forEachIndexed { index, point ->
            val animation = animations[index]
            val x = left + slot * (index + 0.5f)
            val height = plotHeight * animation.height.value
            val scale = animation.scale.value
            val alpha = animation.alpha.value
            if (point.completionRate == null || point.scheduledTasks == 0) {
                drawCircle(ink.copy(alpha = alpha), radius = 2.5.dp.toPx(), center = Offset(x, bottom))
            } else if (height > 0.5f) {
                val scaledWidth = barWidth * scale
                val scaledHeight = height * scale
                drawRoundRect(
                    color = ink.copy(alpha = alpha),
                    topLeft = Offset(x - scaledWidth / 2f, bottom - scaledHeight),
                    size = Size(scaledWidth, scaledHeight),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(scaledWidth / 2f),
                )
            } else {
                drawCircle(ink.copy(alpha = alpha), radius = 2.5.dp.toPx() * scale, center = Offset(x, bottom))
            }
            val label = axisLabels.getOrNull(index).orEmpty()
            if (label.isNotEmpty()) {
                drawContext.canvas.nativeCanvas.drawText(label, x, size.height - 2.dp.toPx(), textPaint)
            }
            if (point.isToday) {
                val markerY = if (height > 0.5f) bottom - height else bottom
                drawCircle(ink, radius = 7.dp.toPx(), center = Offset(x, markerY), style = Stroke(1.5.dp.toPx()))
            }
        }
        }
        if (points.none { it.completionRate != null }) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Box(Modifier.offset(y = (-24).dp)) {
                    Text(stringResource(R.string.stats_chart_no_data), style = EvoloTheme.typography.caption, color = EvoloTheme.colors.inkSecondary)
                }
            }
        }
    }
}

private class ChartSlotAnimation {
    val height = Animatable(0f)
    val alpha = Animatable(0f)
    val scale = Animatable(1f)
}

@Composable
private fun Heatmap(
    days: List<DayStats?>,
    todayEpochDay: Long,
    selectedEpochDay: Long?,
    motionEnabled: Boolean,
    onSelect: (Long) -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val ink = EvoloTheme.colors.ink
    val inkSecondary = EvoloTheme.colors.inkSecondary
    val alphas = remember(days) { List(12) { Animatable(0f) } }
    val weeks = remember(days) { days.chunked(7) }
    val monthSpans = remember(days) {
        buildList {
            weeks.firstOrNull()?.firstOrNull { it != null }?.let { first ->
                add(0 to LocalDate.ofEpochDay(first.epochDay))
            }
            weeks.forEachIndexed { column, week ->
                week.firstOrNull { day -> day?.let { LocalDate.ofEpochDay(it.epochDay).dayOfMonth == 1 } == true }
                    ?.let { day ->
                        if (none { span -> span.first == column }) add(column to LocalDate.ofEpochDay(day.epochDay))
                    }
            }
        }
    }
    val pressScale = remember { Animatable(1f) }
    var pressedIndex by remember { mutableIntStateOf(-1) }
    val selection = rememberUpdatedState(onSelect)
    LaunchedEffect(days, motionEnabled) {
        if (!motionEnabled) {
            alphas.forEach { it.snapTo(1f) }
        } else {
            alphas.forEachIndexed { column, alpha ->
                launch {
                    delay(column * 10L)
                    alpha.animateTo(1f, Motion.Fade)
                }
            }
        }
    }
    val dayDescription = stringResource(R.string.stats_heatmap_accessibility)
    val hapticSelect = rememberHapticAction(onClick = {}, type = HapticFeedbackType.SegmentTick)
    val selectedDay = selectedEpochDay ?: todayEpochDay
    val actions = listOf(
        CustomAccessibilityAction(context.getString(R.string.stats_previous_day)) {
            hapticSelect()
            selection.value(selectedDay - 1)
            true
        },
        CustomAccessibilityAction(context.getString(R.string.stats_next_day)) {
            hapticSelect()
            selection.value(minOf(selectedDay + 1, todayEpochDay))
            true
        },
        CustomAccessibilityAction(context.getString(R.string.stats_today)) {
            hapticSelect()
            selection.value(todayEpochDay)
            true
        },
    )
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(184.dp)
            .pointerInput(days, todayEpochDay, motionEnabled) {
                detectTapGestures(
                    onPress = { point ->
                        val index = heatmapHitTest(point, size.width, density.density)
                        pressedIndex = index ?: -1
                        if (index != null && motionEnabled) pressScale.animateTo(0.97f, Motion.Press)
                        tryAwaitRelease()
                        if (motionEnabled) pressScale.animateTo(1f, Motion.Press) else pressScale.snapTo(1f)
                        pressedIndex = -1
                    },
                    onTap = { point ->
                        heatmapHitTest(point, size.width, density.density)?.let { index ->
                            days[index]?.let {
                                hapticSelect()
                                selection.value(it.epochDay)
                            }
                        }
                    },
                )
            }
            .semantics {
                contentDescription = dayDescription
                collectionInfo = CollectionInfo(rowCount = 7, columnCount = 12)
                customActions = actions
                if (selectedEpochDay != null) {
                    stateDescription = LocalDate.ofEpochDay(selectedEpochDay).toString()
                }
                onClick(label = dayDescription) {
                    selection.value(todayEpochDay)
                    true
                }
            },
    ) {
        val leftLabel = 24.dp.toPx()
        val header = 20.dp.toPx()
        val rowPitch = 22.dp.toPx()
        val colPitch = (size.width - leftLabel) / 12f
        val cellSize = minOf(16.dp.toPx(), colPitch - 2.dp.toPx())
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkSecondary.toArgb()
            textSize = with(density) { EvoloTheme.typography.caption.fontSize.toPx() }
            textAlign = Paint.Align.LEFT
        }
        val monthPaint = Paint(labelPaint).apply { textAlign = Paint.Align.CENTER }
        val weekdayLabels = listOf("一", "", "三", "", "五", "", "")
        weekdayLabels.forEachIndexed { row, label ->
            if (label.isNotEmpty()) {
                drawContext.canvas.nativeCanvas.drawText(label, 0f, header + rowPitch * (row + 0.5f) + labelPaint.textSize * 0.35f, labelPaint)
            }
        }
        monthSpans.forEach { (column, monthDate) ->
            val label = if (monthDate.monthValue == 1) "${monthDate.year}" else "${monthDate.monthValue}月"
            val rawX = leftLabel + colPitch * (column + 0.5f)
            val halfText = monthPaint.measureText(label) / 2f
            val x = rawX.coerceIn(leftLabel + halfText, size.width - halfText)
            drawContext.canvas.nativeCanvas.drawText(label, x, 12.dp.toPx(), monthPaint)
        }
        days.forEachIndexed { index, day ->
            val column = index / 7
            val row = index % 7
            val center = Offset(leftLabel + colPitch * (column + 0.5f), header + rowPitch * (row + 0.5f))
            val scale = if (pressedIndex == index) pressScale.value else 1f
            val sizePx = cellSize * scale
            val topLeft = Offset(center.x - sizePx / 2f, center.y - sizePx / 2f)
            val completion = day?.takeIf { it.scheduledTasks > 0 }?.completionRate
            val alpha = when {
                completion == null -> 0.08f
                completion >= 1f -> 1f
                completion >= 0.75f -> 0.70f
                completion >= 0.5f -> 0.45f
                completion > 0f -> 0.25f
                else -> 0.08f
            }
            drawRoundRect(
                color = ink.copy(alpha = alpha * alphas[column].value),
                topLeft = topLeft,
                size = Size(sizePx, sizePx),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
            )
            if (day?.epochDay == selectedDay) {
                drawRoundRect(
                    color = ink,
                    topLeft = topLeft,
                    size = Size(sizePx, sizePx),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
                    style = Stroke(1.5.dp.toPx()),
                )
            }
        }
    }
}

private fun heatmapHitTest(point: Offset, widthPx: Int, density: Float): Int? {
    val left = 24.dp.value * density
    val header = 20.dp.value * density
    val rowPitch = 22.dp.value * density
    val colPitch = (widthPx - left) / 12f
    val col = ((point.x - left) / colPitch).toInt()
    val row = ((point.y - header) / rowPitch).toInt()
    if (col !in 0..11 || row !in 0..6) return null
    if (point.x < left || point.y < header) return null
    return col * 7 + row
}

@Composable
private fun SelectionDetails(state: StatsUiState, motionEnabled: Boolean) {
    val summary = state.selectionSummary
    Column(
        Modifier
            .fillMaxWidth()
            .animateContentSize(if (motionEnabled) Motion.standardSpec() else snap()),
        verticalArrangement = Arrangement.spacedBy(EvoloSpacing.lg),
    ) {
        if (summary == null || summary.scheduledTasks == 0) {
            Text(stringResource(R.string.stats_no_schedule), style = EvoloTheme.typography.body, color = EvoloTheme.colors.inkSecondary)
        } else {
            AnimatedContent(
                targetState = summary,
                transitionSpec = {
                    if (motionEnabled) fadeIn(Motion.Fade) togetherWith fadeOut(Motion.Fade)
                    else fadeIn(snap()) togetherWith fadeOut(snap())
                },
                label = "statsSelectionDetails",
            ) { detail ->
                Column(verticalArrangement = Arrangement.spacedBy(EvoloSpacing.lg)) {
                    val date = LocalDate.ofEpochDay(detail.startEpochDay)
                    val title = if (state.selectionUnit == StatsSelectionUnit.MONTH) {
                        stringResource(R.string.stats_month_summary, date.year, date.monthValue, detail.completedTasks, detail.scheduledTasks)
                    } else {
                        stringResource(R.string.stats_day_summary, date.monthValue, date.dayOfMonth, detail.completedTasks, detail.scheduledTasks)
                    }
                    Text(
                        text = if (detail.leaveTasks > 0) stringResource(R.string.stats_leave_summary, title, detail.leaveTasks) else title,
                        style = EvoloTheme.typography.headline,
                        color = EvoloTheme.colors.ink,
                    )
                    if (state.selectionUnit == StatsSelectionUnit.DAY) {
                        detail.dayTasks.forEach { StatsDayTaskRow(it) }
                    } else {
                        detail.taskRates.forEach { TaskRateRow(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsDayTaskRow(item: StatsDayTask) {
    val done = item.status == com.evolo.app.data.db.CheckInStatus.DONE
    val statusLabel = stringResource(
        when {
            done -> R.string.stats_done
            item.status == CheckInStatus.LEAVE -> R.string.stats_leave_status
            else -> R.string.stats_not_done
        },
    )
    val details = listOfNotNull(
        item.task.targetMinutes?.let { stringResource(R.string.task_minutes_value, it) },
        stringResource(R.string.points_value, item.task.points),
        if (item.status == CheckInStatus.LEAVE) stringResource(R.string.leave) else null,
    ).joinToString(" · ")
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(48.dp).semantics {
                contentDescription = item.task.title
                role = Role.Checkbox
                stateDescription = statusLabel
            },
            contentAlignment = Alignment.Center,
        ) { CompletionMark(done) }
        Spacer(Modifier.width(EvoloSpacing.md))
        Column(verticalArrangement = Arrangement.spacedBy(EvoloSpacing.xs)) {
            Text(item.task.title, style = EvoloTheme.typography.headline, color = EvoloTheme.colors.ink)
            Text(details, style = EvoloTheme.typography.caption, color = EvoloTheme.colors.inkSecondary)
        }
    }
}

@Composable
private fun TaskRateList(items: List<TaskCompletionRate>) {
    if (items.isEmpty()) {
        Text(stringResource(R.string.stats_chart_no_data), style = EvoloTheme.typography.body, color = EvoloTheme.colors.inkSecondary)
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(EvoloSpacing.lg)) {
            items.forEach { TaskRateRow(it) }
        }
    }
}

@Composable
private fun TaskRateRow(item: TaskCompletionRate) {
    Column(verticalArrangement = Arrangement.spacedBy(EvoloSpacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(item.title, modifier = Modifier.weight(1f), style = EvoloTheme.typography.body, color = EvoloTheme.colors.ink)
            Text("${(item.completionRate * 100).toInt()}%", style = EvoloTheme.typography.caption, color = EvoloTheme.colors.inkSecondary)
        }
        Box(
            Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(EvoloTheme.colors.ink.copy(alpha = 0.08f)),
        ) {
            Box(
                Modifier.fillMaxWidth(item.completionRate.coerceIn(0f, 1f)).fillMaxHeight()
                    .clip(CircleShape).background(EvoloTheme.colors.ink),
            )
        }
        val extra = if (item.leaveTasks > 0) " · ${stringResource(R.string.stats_leave_count, item.leaveTasks)}" else ""
        Text(
            text = stringResource(R.string.stats_task_rate_detail, item.completedTasks, item.scheduledTasks) + extra,
            style = EvoloTheme.typography.caption,
            color = EvoloTheme.colors.inkSecondary,
        )
    }
}

@Composable
private fun StatsLoadingSkeleton(motionEnabled: Boolean, chart: Boolean = false, heatmap: Boolean = false) {
    val pulse = remember { Animatable(0.12f) }
    LaunchedEffect(motionEnabled) {
        if (motionEnabled) {
            while (true) {
                pulse.animateTo(0.16f, Motion.Pulse)
                pulse.animateTo(0.08f, Motion.Pulse)
            }
        } else pulse.snapTo(0.12f)
    }
    val ink = EvoloTheme.colors.ink
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(EvoloSpacing.lg)) {
        when {
            chart -> {
                Box(Modifier.fillMaxWidth().height(48.dp).graphicsLayer { alpha = pulse.value }.background(EvoloTheme.colors.ink, RoundedCornerShape(18.dp)))
                Box(Modifier.fillMaxWidth().height(188.dp).graphicsLayer { alpha = pulse.value }.background(EvoloTheme.colors.ink, RoundedCornerShape(12.dp)))
            }
            heatmap -> {
                Box(Modifier.fillMaxWidth().height(184.dp).graphicsLayer { alpha = pulse.value }.background(EvoloTheme.colors.ink, RoundedCornerShape(12.dp)))
            }
            else -> Row(horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.md)) {
                repeat(3) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(EvoloSpacing.sm)) {
                        Box(Modifier.width(64.dp).height(14.dp).graphicsLayer { alpha = pulse.value }.background(ink, RoundedCornerShape(4.dp)))
                        Box(Modifier.width(72.dp).height(48.dp).graphicsLayer { alpha = pulse.value }.background(ink, RoundedCornerShape(8.dp)))
                    }
                }
            }
        }
    }
}
