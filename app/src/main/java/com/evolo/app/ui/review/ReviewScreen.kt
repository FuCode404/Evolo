package com.evolo.app.ui.review

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.evolo.app.R
import com.evolo.app.data.db.ReviewStatus
import com.evolo.app.data.db.ReviewWithAdjustments
import com.evolo.app.ui.theme.EvoloCorner
import com.evolo.app.ui.theme.EvoloTheme
import com.evolo.app.ui.theme.EvoloSpacing
import com.evolo.app.ui.theme.pressScale
import com.evolo.app.ui.theme.rememberPressScaleInteractionSource
import com.evolo.app.ui.theme.screenContentPadding
import com.evolo.app.ui.components.EvoloCard
import com.evolo.app.ui.components.EvoloPrimaryButton
import com.evolo.app.ui.components.EvoloTextButton
import java.time.LocalDate

@Composable
fun ReviewScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: ReviewViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    Column(modifier = Modifier.fillMaxSize().padding(screenContentPadding())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val interactionSource = rememberPressScaleInteractionSource()
            IconButton(
                onClick = onBack,
                modifier = Modifier.pressScale(interactionSource),
                interactionSource = interactionSource,
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Text(stringResource(R.string.review_title), style = EvoloTheme.typography.title, color = EvoloTheme.colors.ink)
        }
        val weekStart = LocalDate.ofEpochDay(state.weekStartEpochDay)
        Text(
            stringResource(R.string.review_week, weekStart.monthValue, weekStart.dayOfMonth),
            color = EvoloTheme.colors.inkSecondary,
        )
        Spacer(Modifier.height(10.dp))
        when {
            state.isLoading && state.review == null -> Text(stringResource(R.string.ai_thinking), color = EvoloTheme.colors.inkSecondary)
            state.review != null -> ReviewContent(state, viewModel)
            state.errorMessage != null -> {
                Text(stringResource(state.errorMessage!!), color = EvoloTheme.colors.inkSecondary)
                Row {
                    if (state.errorMessage == R.string.ai_config_required) {
                        EvoloTextButton(stringResource(R.string.ai_open_settings), onOpenSettings)
                    }
                    EvoloTextButton(stringResource(R.string.ai_retry), viewModel::retry)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.ReviewContent(state: ReviewUiState, viewModel: ReviewViewModel) {
    val review = state.review ?: return
    val finished = review.review.status == ReviewStatus.APPLIED
    LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(bottom = EvoloSpacing.xxl),
        verticalArrangement = Arrangement.spacedBy(EvoloSpacing.md),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.review_overall), style = EvoloTheme.typography.labelLarge)
                Text(
                    stringResource(R.string.review_rate, (review.review.overallRate * 100).toInt()),
                    style = EvoloTheme.typography.headline,
                )
                Text(review.review.summary, color = EvoloTheme.colors.inkSecondary)
            }
        }
        if (review.adjustments.isNotEmpty()) {
            item { Text(stringResource(R.string.review_suggestions), style = EvoloTheme.typography.titleMedium) }
            items(review.adjustments, key = { it.id }) { adjustment ->
                val interactionSource = rememberPressScaleInteractionSource()
                EvoloCard {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Checkbox(
                            checked = adjustment.applied || adjustment.selected,
                            enabled = !finished && !adjustment.applied,
                            onCheckedChange = { viewModel.setSelected(adjustment.id, it) },
                            modifier = Modifier.pressScale(interactionSource),
                            interactionSource = interactionSource,
                            colors = CheckboxDefaults.colors(
                                checkedColor = EvoloTheme.colors.ink,
                                uncheckedColor = EvoloTheme.colors.inkSecondary,
                                checkmarkColor = EvoloTheme.colors.background,
                            ),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(adjustment.taskTitle, style = EvoloTheme.typography.labelLarge)
                            Text(actionLabel(adjustment.action), style = EvoloTheme.typography.body)
                            Text(
                                stringResource(R.string.review_value_change, adjustment.currentValue, adjustment.newValue),
                                color = EvoloTheme.colors.inkSecondary,
                            )
                            Text(adjustment.reason, color = EvoloTheme.colors.inkSecondary)
                        }
                    }
                }
            }
        }
        item { Text(review.review.encouragement, color = EvoloTheme.colors.inkSecondary) }
        state.errorMessage?.let { error -> item { Text(stringResource(error), color = EvoloTheme.colors.inkSecondary) } }
    }
    EvoloPrimaryButton(
        text = stringResource(if (finished) R.string.review_applied else R.string.review_apply_selected),
        onClick = viewModel::applySelected,
        modifier = Modifier.fillMaxWidth().padding(top = EvoloSpacing.sm),
        enabled = !finished && !state.isApplying && review.adjustments.any { it.selected && !it.applied },
    )
}

@Composable
private fun actionLabel(action: String) = stringResource(
    when (action) {
        "INCREASE_TARGET" -> R.string.review_increase_target
        "DECREASE_TARGET" -> R.string.review_decrease_target
        "CHANGE_WEEKDAYS" -> R.string.review_change_weekdays
        "PAUSE_TASK" -> R.string.review_pause_task
        else -> R.string.review_change_points
    },
)
