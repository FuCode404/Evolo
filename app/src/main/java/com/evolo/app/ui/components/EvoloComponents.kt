package com.evolo.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import com.evolo.app.ui.theme.EvoloCorner
import com.evolo.app.ui.theme.EvoloSpacing
import com.evolo.app.ui.theme.EvoloTheme
import com.evolo.app.ui.theme.LocalMotionEnabled
import com.evolo.app.ui.theme.Motion
import com.evolo.app.ui.theme.pressScale
import com.evolo.app.ui.theme.rememberHapticAction
import com.evolo.app.R

@Composable
fun EvoloPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    minHeight: Dp = 48.dp,
) {
    EvoloButtonSurface(text, onClick, modifier, enabled, filled = true, leading = leading, minHeight = minHeight)
}

@Composable
fun EvoloSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    minHeight: Dp = 48.dp,
) {
    EvoloButtonSurface(text, onClick, modifier, enabled, filled = false, leading = leading, minHeight = minHeight)
}

@Composable
fun EvoloButtonPair(
    primaryText: String,
    onPrimary: () -> Unit,
    secondaryText: String,
    onSecondary: () -> Unit,
    modifier: Modifier = Modifier,
    primaryEnabled: Boolean = true,
    secondaryEnabled: Boolean = true,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.sm)) {
        EvoloPrimaryButton(primaryText, onPrimary, Modifier.weight(1f), enabled = primaryEnabled)
        EvoloTextButton(secondaryText, onSecondary, Modifier.weight(1f), enabled = secondaryEnabled)
    }
}

@Composable
private fun EvoloButtonSurface(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    filled: Boolean,
    leading: (@Composable () -> Unit)?,
    minHeight: Dp,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = EvoloCorner.Control
    val background = if (filled) EvoloTheme.colors.ink else EvoloTheme.colors.surface
    val foreground = if (filled && enabled) EvoloTheme.colors.background else EvoloTheme.colors.ink
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = minHeight)
            .clip(shape)
            .then(if (filled) Modifier.background(background.copy(alpha = if (enabled) 1f else 0.12f)) else Modifier.border(1.dp, EvoloTheme.colors.ink.copy(alpha = if (enabled) 0.6f else 0.24f), shape))
            .pressScale(interaction)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = EvoloSpacing.lg, vertical = EvoloSpacing.sm),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            CompositionLocalProvider(LocalContentColor provides foreground) { leading() }
            Spacer(Modifier.width(EvoloSpacing.xs))
        }
        Text(text, style = EvoloTheme.typography.labelLarge, color = foreground.copy(alpha = if (enabled) 1f else 0.45f), maxLines = 1)
    }
}

@Composable
fun EvoloTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .pressScale(interaction)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = EvoloSpacing.md, vertical = EvoloSpacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = EvoloTheme.typography.labelLarge, color = EvoloTheme.colors.ink.copy(alpha = if (enabled) 1f else 0.45f))
    }
}

@Composable
fun EvoloSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val motionEnabled = LocalMotionEnabled.current
    val trackWidth = 52.dp
    val trackHeight = 32.dp
    val thumbSize = 24.dp
    val inset = 4.dp
    val offset by animateDpAsState(
        targetValue = if (checked) trackWidth - thumbSize - inset else inset,
        animationSpec = if (motionEnabled) Motion.standardSpec() else snap(),
        label = "evoloSwitchThumb",
    )
    val trackShape = CircleShape
    val trackColor by animateColorAsState(
        if (checked) EvoloTheme.colors.ink else EvoloTheme.colors.ink.copy(alpha = 0f),
        if (motionEnabled) Motion.standardSpec() else snap(), label = "switchTrackColor",
    )
    val thumbColor by animateColorAsState(
        if (checked) EvoloTheme.colors.background else EvoloTheme.colors.ink.copy(alpha = 0.48f),
        if (motionEnabled) Motion.standardSpec() else snap(), label = "switchThumbColor",
    )
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(width = trackWidth, height = 48.dp)
            .clip(CircleShape)
            .semantics { toggleableState = if (checked) ToggleableState.On else ToggleableState.Off }
            .toggleable(value = checked, enabled = enabled, interactionSource = interaction, indication = null, role = Role.Switch, onValueChange = onCheckedChange),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.size(trackWidth, trackHeight).border(1.dp, EvoloTheme.colors.line, trackShape).background(trackColor, trackShape))
        Box(
            Modifier
                .offset(x = offset, y = 0.dp)
                .size(thumbSize)
                .background(thumbColor, CircleShape),
        )
    }
}

@Composable
fun EvoloSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return
    val shape = RoundedCornerShape(24.dp)
    val motionEnabled = LocalMotionEnabled.current
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(EvoloTheme.colors.surface)
            .border(1.dp, EvoloTheme.colors.line, shape)
            .padding(EvoloSpacing.xs),
    ) {
        val slot = maxWidth / options.size
        val offset by animateDpAsState(
            targetValue = slot * selectedIndex.coerceIn(options.indices),
            animationSpec = if (motionEnabled) Motion.standardSpec() else snap(),
            label = "evoloSegmentOffset",
        )
        Box(
            Modifier.offset(x = offset).width(slot).fillMaxHeight()
                .clip(CircleShape).background(EvoloTheme.colors.ink),
        )
        Row(Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                val color by animateColorAsState(
                    if (selected) EvoloTheme.colors.background else EvoloTheme.colors.inkSecondary,
                    animationSpec = if (motionEnabled) Motion.standardSpec() else snap(),
                    label = "evoloSegmentText",
                )
                val interaction = remember { MutableInteractionSource() }
                val select = rememberHapticAction(HapticFeedbackType.SegmentTick) { onSelected(index) }
                Box(
                    Modifier.weight(1f).height(40.dp).pressScale(interaction)
                        .clickable(interactionSource = interaction, indication = null, role = Role.Tab, onClick = select),
                    contentAlignment = Alignment.Center,
                ) { Text(label, style = EvoloTheme.typography.labelLarge, color = color) }
            }
        }
    }
}

@Composable
fun EvoloTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    placeholder: String? = null,
    suffix: String? = null,
    supportingText: String? = null,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    isError: Boolean = false,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(EvoloSpacing.xs)) {
    Text(label, style = EvoloTheme.typography.caption, color = EvoloTheme.colors.inkSecondary)
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
        enabled = enabled,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        isError = isError,
        visualTransformation = visualTransformation,
        placeholder = placeholder?.let { { Text(it, style = EvoloTheme.typography.body) } },
        suffix = suffix?.let { { Text(it, style = EvoloTheme.typography.caption, color = EvoloTheme.colors.inkSecondary) } },
        supportingText = supportingText?.let { { Text(it, style = EvoloTheme.typography.caption) } },
        shape = RoundedCornerShape(14.dp),
        textStyle = EvoloTheme.typography.body,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = EvoloTheme.colors.ink,
            unfocusedTextColor = EvoloTheme.colors.ink,
            focusedBorderColor = EvoloTheme.colors.ink,
            unfocusedBorderColor = EvoloTheme.colors.line,
            focusedLabelColor = EvoloTheme.colors.ink,
            unfocusedLabelColor = EvoloTheme.colors.inkSecondary,
            cursorColor = EvoloTheme.colors.ink,
        ),
    )
    }
}

@Composable
fun EvoloActionRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val motionEnabled = LocalMotionEnabled.current
    Row(
        modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
            .pressScale(enabled = enabled, role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.sm),
    ) {
        Text(label, modifier = Modifier.weight(1f), style = EvoloTheme.typography.body, color = EvoloTheme.colors.ink)
        AnimatedContent(
            targetState = value,
            transitionSpec = {
                fadeIn(if (motionEnabled) Motion.Fade else snap()) togetherWith
                    fadeOut(if (motionEnabled) Motion.Fade else snap())
            },
            label = "actionRowValue",
        ) { text -> Text(text, style = EvoloTheme.typography.body, color = EvoloTheme.colors.inkSecondary) }
        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = EvoloTheme.colors.inkSecondary, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun EvoloTimeField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    enabled: Boolean = true,
) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(EvoloSpacing.xs)) {
        EvoloActionRow(label, value.ifBlank { stringResource(R.string.not_set) }, enabled = enabled, onClick = {
            focusManager.clearFocus()
            keyboard?.hide()
            pickerOpen = true
        })
        error?.let { Text(it, style = EvoloTheme.typography.caption, color = EvoloTheme.colors.inkSecondary) }
    }
    if (pickerOpen) {
        EvoloTimePickerSheet(
            initial = value,
            onConfirm = { onValueChange(it); pickerOpen = false },
            onClear = if (value.isNotBlank()) ({ onValueChange(""); pickerOpen = false }) else null,
            onDismiss = { pickerOpen = false },
        )
    }
}

@Composable
fun EvoloCard(
    modifier: Modifier = Modifier,
    containerColor: androidx.compose.ui.graphics.Color = EvoloTheme.colors.surface,
    borderColor: androidx.compose.ui.graphics.Color? = EvoloTheme.colors.line,
    onClick: (() -> Unit)? = null,
    onClickRole: Role? = null,
    fillWidth: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier.then(if (fillWidth) Modifier.fillMaxWidth() else Modifier.wrapContentWidth())
            .clip(EvoloCorner.Card)
            .background(containerColor)
            .then(if (borderColor != null) Modifier.border(1.dp, borderColor, EvoloCorner.Card) else Modifier)
            .then(
                if (onClick != null) Modifier.pressScale(interaction)
                    .clickable(interactionSource = interaction, indication = null, role = onClickRole, onClick = onClick)
                else Modifier,
            ),
    ) { content() }
}

@Composable
fun EvoloDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        containerColor = EvoloTheme.colors.surfaceHigh,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, EvoloTheme.colors.line),
        content = { content() },
    )
}

@Composable
fun EvoloDropdownMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    DropdownMenuItem(
        text = { Text(text, style = EvoloTheme.typography.body) },
        onClick = onClick,
        modifier = modifier,
        leadingIcon = leadingIcon,
    )
}

@Composable
fun EvoloSectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, style = EvoloTheme.typography.caption, color = EvoloTheme.colors.inkSecondary)
}
