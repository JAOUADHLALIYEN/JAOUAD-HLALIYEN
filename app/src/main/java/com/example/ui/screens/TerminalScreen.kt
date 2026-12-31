package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.TerminalSession
import com.example.model.TerminalSettings
import com.example.ui.components.ExtraKeysBar
import com.example.ui.components.SessionTabsStrip
import com.example.ui.components.TerminalOutputList
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTerminalPalette

@Composable
fun TerminalScreen(
    sessions: List<TerminalSession>,
    activeSession: TerminalSession,
    promptPrefix: String,
    commandInput: String,
    settings: TerminalSettings,
    ctrlActive: Boolean,
    altActive: Boolean,
    onCommandChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onRunCommand: (String) -> Unit,
    onInsertCommand: (String) -> Unit,
    onSelectSession: (String) -> Unit,
    onCloseSession: (String) -> Unit,
    onNewSession: () -> Unit,
    onClearSession: () -> Unit,
    onTabComplete: () -> Unit,
    onToggleCtrl: () -> Unit,
    onToggleAlt: () -> Unit,
    onHistoryUp: () -> Unit,
    onHistoryDown: () -> Unit,
    onInsertToken: (String) -> Unit,
    onQuickAi: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTerminalPalette.current
    val listState = rememberLazyListState()

    LaunchedEffect(activeSession.id, activeSession.lines.size) {
        if (activeSession.lines.isNotEmpty()) {
            listState.animateScrollToItem(activeSession.lines.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .imePadding()
    ) {
        SessionTabsStrip(
            sessions = sessions,
            activeSessionId = activeSession.id,
            onSelectSession = onSelectSession,
            onCloseSession = onCloseSession,
            onNewSession = onNewSession,
            onClearSession = onClearSession
        )
        HorizontalDivider(color = palette.border, thickness = 1.dp)

        TerminalOutputList(
            lines = activeSession.lines,
            listState = listState,
            fontSizeSp = settings.fontSizeSp,
            softWrap = settings.softWrap,
            showTimestamps = settings.showTimestamps,
            onRunCommand = onRunCommand,
            onInsertCommand = onInsertCommand,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )

        HorizontalDivider(color = palette.border, thickness = 1.dp)

        // Command Input Line
        Surface(
            color = palette.chrome,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = buildString {
                        if (ctrlActive) append("CTRL+ ")
                        if (altActive) append("ALT+ ")
                        append(promptPrefix)
                    },
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = settings.fontSizeSp.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (ctrlActive || altActive) palette.warning else palette.promptUser,
                    maxLines = 1
                )

                BasicTextField(
                    value = commandInput,
                    onValueChange = onCommandChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = settings.fontSizeSp.sp,
                        color = palette.output
                    ),
                    cursorBrush = SolidColor(palette.promptUser),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Send
                    ),
                    keyboardActions = KeyboardActions(onSend = { onSubmit() }),
                    decorationBox = { inner ->
                        if (commandInput.isEmpty()) {
                            Text(
                                text = stringResource(R.string.hint_command),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = (settings.fontSizeSp - 1).coerceAtLeast(10).sp,
                                color = palette.muted,
                                maxLines = 1
                            )
                        }
                        inner()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("terminal_command_input")
                )

                Surface(
                    color = palette.promptUser.copy(alpha = if (commandInput.isNotBlank()) 0.20f else 0.08f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, palette.promptUser.copy(alpha = 0.4f))
                ) {
                    IconButton(
                        onClick = onSubmit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .testTag("terminal_run_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = stringResource(R.string.action_run),
                            tint = palette.promptUser,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (settings.showExtraKeys) {
            HorizontalDivider(color = palette.border, thickness = 0.5.dp)
            ExtraKeysBar(
                ctrlActive = ctrlActive,
                altActive = altActive,
                onTab = onTabComplete,
                onToggleCtrl = onToggleCtrl,
                onToggleAlt = onToggleAlt,
                onHistoryUp = onHistoryUp,
                onHistoryDown = onHistoryDown,
                onInsertToken = onInsertToken,
                onQuickAi = onQuickAi
            )
        }
    }
}
