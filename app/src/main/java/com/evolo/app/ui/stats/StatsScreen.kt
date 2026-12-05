package com.evolo.app.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.evolo.app.R
import com.evolo.app.domain.review.DayStats
import com.evolo.app.domain.review.WeeklyStatsCalculator
import com.evolo.app.ui.theme.EvoloCorner
import com.evolo.app.ui.theme.EvoloTheme
import com.evolo.app.ui.theme.pressScale
import com.evolo.app.ui.theme.rememberPressScaleInteractionSource
import java.time.LocalDate

@Composable
fun StatsScreen(
    onOpenReview: (Long) -> Unit,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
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
            val hasWeeklyData = snapshot.weeks.any { it.completionRate != null }
            val hasHeatmapData = snapshot.days.any { it.scheduledTasks > 0 }
            if (!hasWeeklyData && !hasHeatmapData) {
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
                        Text(stringResource(R.string.stats_weekly), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        if (hasWeeklyData) {
                            WeeklyChart(snapshot.weeks.map { it.completionRate })
                        } else {
                            Text(stringResource(R.string.stats_weekly_no_data), color = EvoloTheme.colors.inkSecondary)
                        }
                    }
                }
                item {
                    Column {
                        Text(stringResource(R.string.stats_heatmap), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        if (hasHeatmapData) {
                            Heatmap(snapshot.days, viewModel::selectDay)
                        } else {
                            Text(stringResource(R.string.stats_heatmap_no_data), color = EvoloTheme.colors.inkSecondary)
                        }
                        state.selectedDay?.let { SelectedDay(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyChart(values: List<Float?>) {
    val ink = EvoloTheme.colors.ink
    val line = EvoloTheme.colors.line
    val axisHeight = 120.dp
    val axisStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp)
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(
            modifier = Modifier.width(34.dp).height(axisHeight).padding(vertical = 4.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("100%", style = axisStyle, color = EvoloTheme.colors.inkSecondary)
            Text("50%", style = axisStyle, color = EvoloTheme.colors.inkSecondary)
            Text("0%", style = axisStyle, color = EvoloTheme.colors.inkSecondary)
        }
        Canvas(modifier = Modifier.weight(1f).height(axisHeight).padding(vertical = 4.dp)) {
            val chartHeight = size.height
            val slotWidth = size.width / values.size.coerceAtLeast(1)
            val barWidth = minOf(10.dp.toPx(), slotWidth * 0.48f)
            listOf(0f, 0.5f, 1f).forEach { rate ->
                val y = chartHeight * (1f - rate)
                drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            }
            values.forEachIndexed { index, value ->
                value?.let { rate ->
                    val x = slotWidth * (index + 0.5f)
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
    }
}

@Composable
private fun Heatmap(days: List<DayStats>, onSelect: (DayStats) -> Unit) {
    val weeks = days.chunked(7).map { week ->
        week.map<DayStats, DayStats?> { it } + List(7 - week.size) { null }
    }
    val monthSpans = mutableListOf<HeatmapMonthSpan>()
    weeks.forEach { week ->
        val month = LocalDate.ofEpochDay(week.filterNotNull().last().epochDay).monthValue
        val previous = monthSpans.lastOrNull()
        if (previous?.month == month) {
            monthSpans[monthSpans.lastIndex] = previous.copy(weekCount = previous.weekCount + 1)
        } else {
            monthSpans.add(HeatmapMonthSpan(month, 1))
        }
    }
    val weekdayLabels = listOf("一", "", "三", "", "五", "", "")
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val labelWidth = 14.dp
        val gap = 2.dp
        val gridWidth = maxWidth - labelWidth - 4.dp
        val weekWidth = (gridWidth - gap * (weeks.size - 1)) / weeks.size
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(labelWidth + 4.dp))
                monthSpans.forEachIndexed { index, span ->
                    if (index > 0) Spacer(Modifier.width(gap))
                    Box(
                        modifier = Modifier
                            .width(weekWidth * span.weekCount + gap * (span.weekCount - 1))
                            .height(16.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text("${span.month}月", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), maxLines = 1)
                    }
                }
            }
            Row(verticalAlignment = Alignment.Top) {
                Column(
                    modifier = Modifier.width(labelWidth),
                    verticalArrangement = Arrangement.spacedBy(gap),
                ) {
                    weekdayLabels.forEach { label ->
                        Box(Modifier.size(weekWidth), contentAlignment = Alignment.Center) {
                            if (label.isNotEmpty()) {
                                Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = EvoloTheme.colors.inkSecondary)
                            }
                        }
                    }
                }
                Spacer(Modifier.width(4.dp))
                weeks.forEachIndexed { weekIndex, week ->
                    if (weekIndex > 0) Spacer(Modifier.width(gap))
                    Column(
                        modifier = Modifier.width(weekWidth),
                        verticalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        week.forEach { day ->
                            val interactionSource = rememberPressScaleInteractionSource()
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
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
                                            .size(weekWidth * 0.82f)
                                            .background(EvoloTheme.colors.ink.copy(alpha = opacity), RoundedCornerShape(3.dp)),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class HeatmapMonthSpan(val month: Int, val weekCount: Int)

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
