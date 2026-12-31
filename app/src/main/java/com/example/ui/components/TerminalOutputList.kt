package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SubdirectoryArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.LineKind
import com.example.model.TerminalLine
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTerminalPalette

@Composable
fun TerminalOutputList(
    lines: List<TerminalLine>,
    listState: LazyListState,
    fontSizeSp: Int,
    softWrap: Boolean,
    showTimestamps: Boolean,
    onRunCommand: (String) -> Unit,
    onInsertCommand: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTerminalPalette.current
    val clipboard = LocalClipboardManager.current

    SelectionContainer(modifier = modifier) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = if (!softWrap) Modifier.horizontalScroll(rememberScrollState()) else Modifier
        ) {
            items(items = lines, key = { it.id }) { line ->
                if (line.kind == LineKind.AI_COMMAND && !line.actionCommand.isNullOrBlank()) {
                    AiInlineCommandCard(
                        command = line.actionCommand,
                        fontSizeSp = fontSizeSp,
                        onRun = { onRunCommand(line.actionCommand) },
                        onInsert = { onInsertCommand(line.actionCommand) },
                        onCopy = { clipboard.setText(AnnotatedString(line.actionCommand)) }
                    )
                } else {
                    val textColor = when (line.kind) {
                        LineKind.BANNER -> palette.promptUser
                        LineKind.INFO -> palette.info
                        LineKind.SUCCESS -> palette.success
                        LineKind.WARNING -> palette.warning
                        LineKind.ERROR -> palette.error
                        LineKind.AI_HEADER -> palette.aiAccent
                        LineKind.AI_BODY -> palette.output
                        else -> palette.output
                    }

                    val content = buildAnnotatedString {
                        if (showTimestamps && line.timestamp.isNotEmpty() && line.kind == LineKind.COMMAND) {
                            withStyle(SpanStyle(color = palette.muted, fontSize = (fontSizeSp - 2).coerceAtLeast(9).sp)) {
                                append("[${line.timestamp}] ")
                            }
                        }
                        if (line.kind == LineKind.COMMAND && line.promptPrefix.isNotEmpty()) {
                            val parts = line.promptPrefix.split(":", limit = 2)
                            if (parts.size == 2) {
                                withStyle(SpanStyle(color = palette.promptUser, fontWeight = FontWeight.Bold)) {
                                    append(parts[0])
                                }
                                withStyle(SpanStyle(color = palette.muted)) {
                                    append(":")
                                }
                                withStyle(SpanStyle(color = palette.promptPath, fontWeight = FontWeight.Bold)) {
                                    append(parts[1])
                                }
                                append(" ")
                            } else {
                                withStyle(SpanStyle(color = palette.promptUser, fontWeight = FontWeight.Bold)) {
                                    append("${line.promptPrefix} ")
                                }
                            }
                        }
                        withStyle(
                            SpanStyle(
                                color = textColor,
                                fontWeight = if (line.kind == LineKind.BANNER || line.kind == LineKind.AI_HEADER) FontWeight.Bold else FontWeight.Normal
                            )
                        ) {
                            append(line.text)
                        }
                    }

                    Text(
                        text = content,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp + 5).sp,
                        softWrap = softWrap,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun AiInlineCommandCard(
    command: String,
    fontSizeSp: Int,
    onRun: () -> Unit,
    onInsert: () -> Unit,
    onCopy: () -> Unit
) {
    val palette = LocalTerminalPalette.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        color = palette.elevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, palette.aiAccent.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = command,
                fontFamily = JetBrainsMonoFamily,
                fontSize = fontSizeSp.sp,
                color = palette.promptUser
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                InlineActionChip(
                    label = stringResource(R.string.action_run),
                    icon = Icons.Filled.PlayArrow,
                    tint = palette.promptUser,
                    onClick = onRun,
                    tag = "ai_inline_run"
                )
                InlineActionChip(
                    label = stringResource(R.string.action_insert),
                    icon = Icons.Filled.SubdirectoryArrowLeft,
                    tint = palette.info,
                    onClick = onInsert,
                    tag = "ai_inline_insert"
                )
                InlineActionChip(
                    label = stringResource(R.string.action_copy),
                    icon = Icons.Filled.ContentCopy,
                    tint = palette.muted,
                    onClick = onCopy,
                    tag = "ai_inline_copy"
                )
            }
        }
    }
}

@Composable
private fun InlineActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    tag: String
) {
    val palette = LocalTerminalPalette.current
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        color = palette.background.copy(alpha = 0.7f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = tint)
        }
    }
}
