package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTerminalPalette

@Composable
fun ExtraKeysBar(
    ctrlActive: Boolean,
    altActive: Boolean,
    onTab: () -> Unit,
    onToggleCtrl: () -> Unit,
    onToggleAlt: () -> Unit,
    onHistoryUp: () -> Unit,
    onHistoryDown: () -> Unit,
    onInsertToken: (String) -> Unit,
    onQuickAi: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTerminalPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.chrome)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ExtraKeyChip("TAB", onClick = onTab, tag = "key_tab")
        ExtraKeyChip("CTRL", active = ctrlActive, onClick = onToggleCtrl, tag = "key_ctrl")
        ExtraKeyChip("ALT", active = altActive, onClick = onToggleAlt, tag = "key_alt")
        ExtraKeyChip("↑", onClick = onHistoryUp, tag = "key_up")
        ExtraKeyChip("↓", onClick = onHistoryDown, tag = "key_down")
        ExtraKeyChip("✦ AI", accent = palette.aiAccent, onClick = onQuickAi, tag = "key_ai")
        ExtraKeyChip("|", onClick = { onInsertToken(" | ") }, tag = "key_pipe")
        ExtraKeyChip(">", onClick = { onInsertToken(" > ") }, tag = "key_redir")
        ExtraKeyChip("~/", onClick = { onInsertToken("~/") }, tag = "key_home")
        ExtraKeyChip("/", onClick = { onInsertToken("/") }, tag = "key_slash")
        ExtraKeyChip("-", onClick = { onInsertToken("-") }, tag = "key_dash")
        ExtraKeyChip("&&", onClick = { onInsertToken(" && ") }, tag = "key_and")
        ExtraKeyChip("\"", onClick = { onInsertToken("\"") }, tag = "key_quote")
    }
}

@Composable
private fun ExtraKeyChip(
    label: String,
    active: Boolean = false,
    accent: Color? = null,
    onClick: () -> Unit,
    tag: String
) {
    val palette = LocalTerminalPalette.current
    val fg = when {
        active -> palette.background
        accent != null -> accent
        else -> palette.output
    }
    val bg = when {
        active -> palette.promptUser
        accent != null -> accent.copy(alpha = 0.14f)
        else -> palette.elevated
    }
    val borderColor = when {
        active -> palette.promptUser
        accent != null -> accent.copy(alpha = 0.5f)
        else -> palette.border
    }

    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        color = bg,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 12.sp,
                fontWeight = if (active || accent != null) FontWeight.Bold else FontWeight.Medium,
                color = fg,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}
