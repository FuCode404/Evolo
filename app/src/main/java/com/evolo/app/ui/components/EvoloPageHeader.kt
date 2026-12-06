package com.evolo.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.evolo.app.R
import com.evolo.app.ui.theme.EvoloSpacing
import com.evolo.app.ui.theme.EvoloTheme
import com.evolo.app.ui.theme.RollingNumber
import com.evolo.app.ui.theme.pressScale

/**
 * 统一页头：第一行 = 标题（可带次要后缀）+ 右侧一个操作/标签；
 * 其后 subtitle、balance 都左对齐到同一条线。
 */
@Composable
fun EvoloPageHeader(
    title: String,
    modifier: Modifier = Modifier,
    titleSuffix: String? = null,
    subtitle: String? = null,
    balance: Int? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(EvoloSpacing.xs)) {
        Row(
            Modifier.fillMaxWidth().height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.md),
        ) {
            Row(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.sm),
            ) {
                Text(
                    title,
                    modifier = Modifier.alignByBaseline(),
                    style = EvoloTheme.typography.title,
                    color = EvoloTheme.colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                titleSuffix?.let {
                    Text(
                        it,
                        modifier = Modifier.alignByBaseline(),
                        style = EvoloTheme.typography.body,
                        color = EvoloTheme.colors.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            actions()
        }
        subtitle?.let {
            Text(it, style = EvoloTheme.typography.caption, color = EvoloTheme.colors.inkSecondary)
        }
        balance?.let { EvoloBalance(it) }
    }
}

/** 积分余额：大数字 + 小号单位，左对齐，数字变化逐位滚动。 */
@Composable
fun EvoloBalance(
    value: Int,
    modifier: Modifier = Modifier,
    unit: String = stringResource(R.string.points_label),
) {
    Row(
        modifier,
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.xs),
    ) {
        RollingNumber(value, style = EvoloTheme.typography.display)
        // 8dp 让单位与数字基线大致对齐；若真机上偏高/偏低，只调这一个值
        Text(
            unit,
            modifier = Modifier.padding(bottom = 8.dp),
            style = EvoloTheme.typography.caption,
            color = EvoloTheme.colors.inkSecondary,
            maxLines = 1,
        )
    }
}

/** 小标签胶囊，如"连续 3 天""全勤奖励 +5"。 */
@Composable
fun EvoloTag(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier
            .background(EvoloTheme.colors.surfaceHigh, CircleShape)
            .padding(horizontal = EvoloSpacing.md, vertical = EvoloSpacing.xs),
        style = EvoloTheme.typography.caption,
        color = EvoloTheme.colors.ink,
        maxLines = 1,
    )
}

/** 区块标题（比 EvoloSectionTitle 重，用于"兑换历史"这类内容区块）。 */
@Composable
fun EvoloBlockTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, style = EvoloTheme.typography.headline, color = EvoloTheme.colors.ink)
}

@Composable
fun EvoloAddButton(description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).background(EvoloTheme.colors.ink, CircleShape)
            .pressScale(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.Add, contentDescription = description, tint = EvoloTheme.colors.background)
    }
}