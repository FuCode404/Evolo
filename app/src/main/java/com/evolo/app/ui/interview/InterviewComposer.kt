package com.evolo.app.ui.interview

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.evolo.app.R
import com.evolo.app.ui.theme.EvoloSpacing
import com.evolo.app.ui.theme.EvoloTheme
import com.evolo.app.ui.theme.LocalMotionEnabled
import com.evolo.app.ui.theme.Motion
import com.evolo.app.ui.theme.pressScale
import com.evolo.app.ui.theme.rememberHapticAction

@Composable
internal fun InterviewComposer(value: String, onValueChange: (String) -> Unit, isReplying: Boolean, onSend: () -> Unit) {
    val motionEnabled = LocalMotionEnabled.current
    val canSend = value.isNotBlank() && !isReplying
    val focusRequester = remember { FocusRequester() }
    val send = rememberHapticAction {
        if (canSend) {
            onSend()
            focusRequester.requestFocus()
        }
    }
    val placeholder = stringResource(R.string.ai_answer_placeholder)
    val shape = RoundedCornerShape(28.dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().padding(top = EvoloSpacing.sm)
            .focusRequester(focusRequester).semantics { contentDescription = placeholder },
        textStyle = EvoloTheme.typography.body.copy(color = EvoloTheme.colors.ink),
        cursorBrush = SolidColor(EvoloTheme.colors.ink),
        singleLine = false,
        maxLines = 3,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
        keyboardActions = KeyboardActions(onSend = { send() }),
        decorationBox = { innerTextField ->
            Row(
                Modifier.fillMaxWidth().background(EvoloTheme.colors.surface, shape)
                    .border(1.dp, EvoloTheme.colors.line, shape)
                    .padding(start = EvoloSpacing.lg, end = EvoloSpacing.xs, top = EvoloSpacing.xs, bottom = EvoloSpacing.xs)
                    .defaultMinSize(minHeight = 48.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(EvoloSpacing.xs),
            ) {
                Box(Modifier.weight(1f).padding(vertical = EvoloSpacing.md)) {
                    if (value.isEmpty()) Text(placeholder, style = EvoloTheme.typography.body, color = EvoloTheme.colors.inkSecondary)
                    innerTextField()
                }
                AnimatedVisibility(
                    visible = canSend,
                    enter = if (motionEnabled) scaleIn(Motion.standardSpec()) + fadeIn(Motion.standardSpec()) else EnterTransition.None,
                    exit = if (motionEnabled) scaleOut(Motion.standardSpec()) + fadeOut(Motion.standardSpec()) else ExitTransition.None,
                ) {
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        Modifier.size(48.dp).focusProperties { canFocus = false }.pressScale(interaction)
                            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = send),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(36.dp).background(EvoloTheme.colors.ink, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = stringResource(R.string.ai_send),
                                tint = EvoloTheme.colors.background, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        },
    )
}
