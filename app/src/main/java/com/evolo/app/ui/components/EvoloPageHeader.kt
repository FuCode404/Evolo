package com.evolo.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import com.evolo.app.R
import com.evolo.app.ui.theme.EvoloSpacing
import com.evolo.app.ui.theme.EvoloTheme
import com.evolo.app.ui.theme.RollingNumber
import com.evolo.app.ui.theme.pressScale

@Composable
fun EvoloPageHeader(
    title: String,
    modifier: Modifier = Modifier,
    titleSuffix: String? = null,
    subtitle: String? = null,
    balance: Int? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(EvoloSpacing.sm)) {
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.sm)) {
                Text(title, style = EvoloTheme.typography.title, color = EvoloTheme.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                titleSuffix?.let { Text(it, style = EvoloTheme.typography.body, color = EvoloTheme.colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            actions()
        }
        if (subtitle != null || balance != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                subtitle?.let { Text(it, style = EvoloTheme.typography.caption, color = EvoloTheme.colors.inkSecondary) }
                Spacer(Modifier.weight(1f))
                balance?.let {
                    Column(horizontalAlignment = Alignment.End) {
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.xs)) {
                            RollingNumber(it)
                            Text(stringResource(R.string.points_label), style = EvoloTheme.typography.caption, color = EvoloTheme.colors.inkSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EvoloAddButton(description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).background(EvoloTheme.colors.ink, CircleShape)
            .pressScale(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.Add, contentDescription = description, tint = EvoloTheme.colors.background)
    }
}
