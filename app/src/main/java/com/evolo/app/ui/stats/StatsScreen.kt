package com.evolo.app.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.draw.clip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.evolo.app.R
import com.evolo.app.data.repo.StatsChartPoint
import com.evolo.app.data.repo.StatsTimeline
import com.evolo.app.domain.review.DayStats
import com.evolo.app.domain.review.WeeklyStatsCalculator
import com.evolo.app.ui.theme.EvoloCorner
import com.evolo.app.ui.theme.EvoloTheme
import com.evolo.app.ui.theme.pressScale
import com.evolo.app.ui.theme.rememberPressScaleInteractionSource
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private enum class ChartRange(val labelResource: Int) {
    WEEK(R.string.stats_range_week),
    MONTH(R.string.stats_range_month),
    YEAR(R.string.stats_range_year),
}

@Composable
fun StatsScreen(
    onOpenReview: (Long) -> Unit,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    var chartRange by rememberSaveable { mutableStateOf(ChartRange.WEEK) }
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    val snapshot = state.snapshot
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Text(stringResource(R.string.stats_title), style = MaterialTheme.typography.titleLarge) }
        if (snapshot == null) {
            item {
                Text(
                    stringResource(if (state.hasError) R.string.stats_retry else R.string.ai_thinking),
                    color = EvoloTheme.colors.inkSecondary,
                )
            }
        } else {
            val hasHeatmapData = snapshot.days.any { it.scheduledTasks > 0 }
            if (snapshot.days.isEmpty()) {
                item { Text(stringResource(R.string.stats_empty), color = EvoloTheme.colors.inkSecondary) }
            } else {
                item {
                    val interactionSource = rememberPressScaleInteractionSource()
                    OutlinedButton(
                        onClick = { onOpenReview(WeeklyStatsCalculator.previousWeekStart(snapshot.todayEpochDay)) },
                        modifier = Modifier.pressScale(interactionSource),
                        interactionSource = interactionSource,
                        shape = EvoloCorner.Control,
                    ) { Text(stringResource(R.string.review_last_week)) }
                }
                item {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.stats_completion_rate), style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.weight(1f))
                            ChartRangeSelector(chartRange, onSelect = { chartRange = it })
                        }
                        Spacer(Modifier.height(8.dp))
                        val points = when (chartRange) {
                            ChartRange.WEEK -> snapshot.weeklyPoints
                            ChartRange.MONTH -> snapshot.monthlyPoints
                            ChartRange.YEAR -> snapshot.yearlyPoints
                        }
                        if (points.any { it.completionRate != null }) {
                            CompletionChart(points, chartRange, snapshot.days.first().epochDay, snapshot.todayEpochDay)
                        } else {
                            Text(stringResource(R.string.stats_chart_no_data), color = EvoloTheme.colors.inkSecondary)
                        }
                    }
                }
                item {
                    Column {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.stats_heatmap), style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.weight(1f))
                            val formatter = DateTimeFormatter.ofPattern("yyyy/M/d")
                            Text(
                                text = "${LocalDate.ofEpochDay(snapshot.days.first().epochDay).format(formatter)} – ${LocalDate.ofEpochDay(snapshot.todayEpochDay).format(formatter)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = EvoloTheme.colors.inkSecondary,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        if (hasHeatmapData) {
                            Heatmap(snapshot.days, viewModel::selectDay)
                        } else {
                            Text(stringResource(R.string.stats_no_schedule), color = EvoloTheme.colors.inkSecondary)
                        }
                        state.selectedDay?.let { SelectedDay(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartRangeSelector(selected: ChartRange, onSelect: (ChartRange) -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .width(144.dp)
            .height(36.dp)
            .clip(shape)
            .background(EvoloTheme.colors.surface)
            .border(1.dp, EvoloTheme.colors.line, shape)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        ChartRange.entries.forEach { range ->
            val interactionSource = rememberPressScaleInteractionSource()
            val isSelected = range == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isSelected) EvoloTheme.colors.ink else EvoloTheme.colors.surface)
                    .pressScale(interactionSource)
                    .selectable(
                        selected = isSelected,
                        role = Role.Tab,
                        interactionSource = interactionSource,
                        indication = null,
                    ) { onSelect(range) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(range.labelResource),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) EvoloTheme.colors.background else EvoloTheme.colors.inkSecondary,
                )
            }
        }
    }
}

@Composable
private fun CompletionChart(points: List<StatsChartPoint>, range: ChartRange, firstPlanEpochDay: Long, todayEpochDay: Long) {
    val ink = EvoloTheme.colors.ink
    val line = EvoloTheme.colors.line
    val axisHeight = 120.dp
    val labelHeight = 18.dp
    val axisStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 14.sp)
    val scrollState = rememberScrollState()
    val minimumSlotWidth = when (range) {
        ChartRange.WEEK -> 24.dp
        ChartRange.MONTH -> 28.dp
        ChartRange.YEAR -> 52.dp
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column {
            Column(
                modifier = Modifier.width(34.dp).height(axisHeight),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                listOf("100%", "50%", "0%").forEach { label ->
                    Box(Modifier.height(20.dp), contentAlignment = Alignment.CenterStart) {
                        Text(label, style = axisStyle, color = EvoloTheme.colors.inkSecondary)
                    }
                }
            }
            Spacer(Modifier.height(labelHeight))
        }
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val slotWidth = maxOf(minimumSlotWidth, maxWidth / points.size.coerceAtLeast(1))
            val chartWidth = slotWidth * points.size
            LaunchedEffect(range, points.size, scrollState.maxValue) {
                scrollState.scrollTo(scrollState.maxValue)
            }
            Column(modifier = Modifier.horizontalScroll(scrollState)) {
                Canvas(modifier = Modifier.width(chartWidth).height(axisHeight).padding(vertical = 10.dp)) {
                    val chartHeight = size.height
                    val slotWidthPx = slotWidth.toPx()
                    val barWidth = minOf(10.dp.toPx(), slotWidthPx * 0.48f)
                    listOf(0f, 0.5f, 1f).forEach { rate ->
                        val y = chartHeight * (1f - rate)
                        drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    }
                    points.forEachIndexed { index, point ->
                        point.completionRate?.let { rate ->
                            val x = slotWidthPx * (index + 0.5f)
                            val barHeight = chartHeight * rate.coerceIn(0f, 1f)
                            if (barHeight > 0f) {
                                drawRoundRect(
                                    color = ink,
                                    topLeft = Offset(x - barWidth / 2f, chartHeight - barHeight),
                                    size = Size(barWidth, barHeight),
                                    cornerRadius = CornerRadius(barWidth / 2f),
                                )
                            } else {
                                drawCircle(ink, radius = 2.dp.toPx(), center = Offset(x, chartHeight - 2.dp.toPx()))
                            }
                        }
                    }
                }
                Row(modifier = Modifier.width(chartWidth)) {
                    points.forEachIndexed { index, point ->
                        val date = LocalDate.ofEpochDay(point.periodStartEpochDay)
                        val label = when (range) {
                            ChartRange.WEEK -> if (points.size <= 6) {
                                val firstDate = LocalDate.ofEpochDay(maxOf(point.periodStartEpochDay, firstPlanEpochDay))
                                "${firstDate.monthValue}/${firstDate.dayOfMonth}"
                            } else {
                                val periodDate = LocalDate.ofEpochDay(minOf(point.periodStartEpochDay + 6, todayEpochDay))
                                val previousDate = points.getOrNull(index - 1)?.let {
                                    LocalDate.ofEpochDay(minOf(it.periodStartEpochDay + 6, todayEpochDay))
                                }
                                when {
                                    index == 0 || previousDate?.year != periodDate.year -> "${periodDate.year}"
                                    previousDate?.monthValue != periodDate.monthValue -> "${periodDate.monthValue}月"
                                    else -> ""
                                }
                            }
                            ChartRange.MONTH -> if (index == 0 || points.size <= 12 || date.monthValue in setOf(1, 4, 7, 10)) {
                                if (date.monthValue == 1 && points.size > 12) "${date.year}" else "${date.monthValue}月"
                            } else {
                                ""
                            }
                            ChartRange.YEAR -> "${date.year}"
                        }
                        Box(
                            modifier = Modifier.width(slotWidth).height(labelHeight),
                            contentAlignment = if (points.size <= 6) Alignment.Center else Alignment.CenterStart,
                        ) {
                            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Heatmap(days: List<DayStats>, onSelect: (DayStats) -> Unit) {
    val weeks = StatsTimeline.calendarWeeks(days)
    val monthSpans = mutableListOf<HeatmapMonthSpan>()
    weeks.forEach { week ->
        val date = LocalDate.ofEpochDay(week.filterNotNull().last().epochDay)
        val previous = monthSpans.lastOrNull()
        if (previous?.let { it.year == date.year && it.month == date.monthValue } == true) {
            monthSpans[monthSpans.lastIndex] = previous.copy(weekCount = previous.weekCount + 1)
        } else {
            monthSpans.add(HeatmapMonthSpan(date.year, date.monthValue, 1))
        }
    }
    val weekdayLabels = listOf("一", "", "三", "", "五", "", "")
    if (weeks.size <= 6) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("一", "二", "三", "四", "五", "六", "日").forEach { label ->
                    Box(Modifier.weight(1f).height(18.dp), contentAlignment = Alignment.Center) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = EvoloTheme.colors.inkSecondary)
                    }
                }
            }
            weeks.forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEach { day ->
                        HeatmapCell(
                            day = day,
                            onSelect = onSelect,
                            cellSize = 18.dp,
                            modifier = Modifier.weight(1f).height(28.dp),
                        )
                    }
                }
            }
        }
    } else {
        val cellSize = 13.dp
        val gap = 2.dp
        val labelWidth = 14.dp
        val scrollState = rememberScrollState()
        val calendarWidth = cellSize * weeks.size + gap * (weeks.size - 1)
        LaunchedEffect(weeks.size, scrollState.maxValue) {
            scrollState.scrollTo(scrollState.maxValue)
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(
                modifier = Modifier.width(labelWidth).padding(top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(gap),
            ) {
                weekdayLabels.forEach { label ->
                    Box(Modifier.size(cellSize), contentAlignment = Alignment.Center) {
                        if (label.isNotEmpty()) {
                            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = EvoloTheme.colors.inkSecondary)
                        }
                    }
                }
            }
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.horizontalScroll(scrollState)) {
                if (weeks.size > 3) {
                    Row(modifier = Modifier.width(calendarWidth)) {
                        monthSpans.forEachIndexed { index, span ->
                            if (index > 0) Spacer(Modifier.width(gap))
                            val spanWidth = cellSize * span.weekCount + gap * (span.weekCount - 1)
                            val labelWidth = if (span.month == 1) 30.dp else 22.dp
                            val labelAlignment = when {
                                spanWidth >= labelWidth -> Alignment.CenterStart
                                index == monthSpans.lastIndex -> Alignment.CenterEnd
                                index == 0 -> Alignment.CenterStart
                                else -> Alignment.Center
                            }
                            Box(
                                modifier = Modifier.width(spanWidth).height(16.dp),
                                contentAlignment = labelAlignment,
                            ) {
                                Text(
                                    text = if (span.month == 1) "${span.year}" else "${span.month}月",
                                    modifier = if (spanWidth < labelWidth) Modifier.requiredWidth(labelWidth) else Modifier,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                Row(modifier = Modifier.width(calendarWidth), verticalAlignment = Alignment.Top) {
                    weeks.forEachIndexed { weekIndex, week ->
                        if (weekIndex > 0) Spacer(Modifier.width(gap))
                        Column(
                            modifier = Modifier.width(cellSize),
                            verticalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            week.forEach { day ->
                                HeatmapCell(day = day, onSelect = onSelect, cellSize = cellSize)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeatmapCell(day: DayStats?, onSelect: (DayStats) -> Unit, cellSize: Dp, modifier: Modifier = Modifier) {
    val interactionSource = rememberPressScaleInteractionSource()
    Box(
        modifier = modifier
            .size(cellSize)
            .pressScale(interactionSource)
            .clickable(
                enabled = day != null,
                interactionSource = interactionSource,
                indication = null,
            ) { day?.let(onSelect) },
        contentAlignment = Alignment.Center,
    ) {
        day?.takeIf { it.scheduledTasks > 0 }?.let {
            val opacity = when {
                it.completionRate >= 1f -> 1f
                it.completionRate >= 0.75f -> 0.70f
                it.completionRate >= 0.5f -> 0.45f
                it.completionRate > 0f -> 0.25f
                else -> 0.08f
            }
            Box(
                modifier = Modifier
                    .size(cellSize * 0.82f)
                    .background(EvoloTheme.colors.ink.copy(alpha = opacity), RoundedCornerShape(3.dp)),
            )
        }
    }
}

private data class HeatmapMonthSpan(val year: Int, val month: Int, val weekCount: Int)

@Composable
private fun SelectedDay(day: DayStats) {
    val date = LocalDate.ofEpochDay(day.epochDay)
    Text(
        text = if (day.scheduledTasks == 0) stringResource(R.string.stats_no_schedule) else
            stringResource(R.string.stats_day_detail, date.monthValue, date.dayOfMonth, day.completedTasks, day.scheduledTasks),
        modifier = Modifier.padding(top = 8.dp),
        color = EvoloTheme.colors.inkSecondary,
    )
}
