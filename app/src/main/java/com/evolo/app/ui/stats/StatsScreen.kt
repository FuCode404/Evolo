package com.evolo.app.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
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
                    val rates = snapshot.weeks.map { it.completionRate }
                    if (rates.any { it != null }) {
                        WeeklyChart(rates)
                    } else {
                        Text(stringResource(R.string.stats_weekly_no_data), color = EvoloTheme.colors.inkSecondary)
                    }
                }
            }
            item {
                Column {
                    Text(stringResource(R.string.stats_heatmap), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Heatmap(snapshot.days, viewModel::selectDay)
                    state.selectedDay?.let { SelectedDay(it) }
                }
            }
        }
    }
}

@Composable
private fun WeeklyChart(values: List<Float?>) {
    val ink = EvoloTheme.colors.ink
    val line = EvoloTheme.colors.line
    Canvas(modifier = Modifier.fillMaxWidth().height(148.dp).padding(horizontal = 4.dp, vertical = 8.dp)) {
        val inset = 8.dp.toPx()
        val width = size.width - inset * 2
        val height = size.height - inset * 2
        for (step in 1..4) {
            val y = inset + height * step / 4f
            drawLine(line, Offset(inset, y), Offset(size.width - inset, y), strokeWidth = 1.dp.toPx())
        }
        val points = values.mapIndexedNotNull { index, value ->
            value?.let {
                val x = inset + width * index / (values.size - 1).coerceAtLeast(1)
                val y = inset + height * (1f - it.coerceIn(0f, 1f))
                index to Offset(x, y)
            }
        }
        points.forEach { (_, point) -> drawCircle(ink, radius = 2.5.dp.toPx(), center = point) }
        points.zipWithNext().forEach { (previous, current) ->
            if (current.first == previous.first + 1) {
                val path = Path().apply {
                    moveTo(previous.second.x, previous.second.y)
                    lineTo(current.second.x, current.second.y)
                }
                drawPath(path, ink, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
            }
        }
    }
}

@Composable
private fun Heatmap(days: List<DayStats>, onSelect: (DayStats) -> Unit) {
    val rows = days.chunked(7).map { week ->
        week.map<DayStats, DayStats?> { it } + List(7 - week.size) { null }
    }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        rows.forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                week.forEach { day ->
                    val interactionSource = rememberPressScaleInteractionSource()
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .pressScale(interactionSource)
                            .clickable(
                                enabled = day != null,
                                interactionSource = interactionSource,
                                indication = null,
                            ) { day?.let(onSelect) },
                        contentAlignment = Alignment.Center,
                    ) {
                        day?.let {
                            val opacity = when {
                                it.scheduledTasks == 0 -> 0.08f
                                it.completionRate >= 1f -> 1f
                                it.completionRate >= 0.75f -> 0.70f
                                it.completionRate >= 0.5f -> 0.45f
                                it.completionRate > 0f -> 0.25f
                                else -> 0.08f
                            }
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .background(EvoloTheme.colors.ink.copy(alpha = opacity), RoundedCornerShape(5.dp)),
                            )
                        }
                    }
                }
            }
        }
    }
}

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
