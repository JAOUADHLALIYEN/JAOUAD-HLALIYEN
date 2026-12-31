package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.PromptStyle
import com.example.model.TerminalSettings
import com.example.ui.theme.AllTerminalPalettes
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTerminalPalette

@Composable
fun SettingsScreen(
    settings: TerminalSettings,
    homePath: String,
    onSetTheme: (String) -> Unit,
    onSetFontSize: (Int) -> Unit,
    onSetSoftWrap: (Boolean) -> Unit,
    onSetShowExtraKeys: (Boolean) -> Unit,
    onSetShowTimestamps: (Boolean) -> Unit,
    onSetPromptStyle: (String) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTerminalPalette.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        Surface(color = palette.chrome, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.titleLarge,
                color = palette.output,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
            )
        }
        HorizontalDivider(color = palette.border)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Theme Selector
                SectionCard(title = stringResource(R.string.settings_theme)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AllTerminalPalettes.forEach { option ->
                            val selected = option.id == settings.themeId
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSetTheme(option.id) }
                                    .testTag("theme_option_${option.id}"),
                                color = option.background,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) option.promptUser else palette.border
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Box(Modifier.size(10.dp).clip(CircleShape).background(option.promptUser))
                                        Box(Modifier.size(10.dp).clip(CircleShape).background(option.promptPath))
                                        Box(Modifier.size(10.dp).clip(CircleShape).background(option.aiAccent))
                                    }
                                    Text(
                                        text = option.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = option.output,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Display Options
                SectionCard(title = stringResource(R.string.settings_appearance)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.settings_font_size, settings.fontSizeSp),
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.output
                        )
                        Slider(
                            value = settings.fontSizeSp.toFloat(),
                            onValueChange = { onSetFontSize(it.toInt()) },
                            valueRange = 11f..18f,
                            steps = 6,
                            colors = SliderDefaults.colors(
                                thumbColor = palette.promptUser,
                                activeTrackColor = palette.promptUser
                            ),
                            modifier = Modifier.testTag("settings_font_slider")
                        )

                        ToggleRow(
                            title = stringResource(R.string.settings_word_wrap),
                            subtitle = stringResource(R.string.settings_word_wrap_desc),
                            checked = settings.softWrap,
                            onCheckedChange = onSetSoftWrap,
                            tag = "settings_wrap_switch"
                        )
                        ToggleRow(
                            title = stringResource(R.string.settings_extra_keys),
                            subtitle = stringResource(R.string.settings_extra_keys_desc),
                            checked = settings.showExtraKeys,
                            onCheckedChange = onSetShowExtraKeys,
                            tag = "settings_extra_keys_switch"
                        )
                        ToggleRow(
                            title = stringResource(R.string.settings_timestamps),
                            subtitle = stringResource(R.string.settings_timestamps_desc),
                            checked = settings.showTimestamps,
                            onCheckedChange = onSetShowTimestamps,
                            tag = "settings_timestamps_switch"
                        )
                    }
                }

                // Prompt Style
                SectionCard(title = stringResource(R.string.settings_prompt_style)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PromptStyle.entries.forEach { style ->
                            val selected = style.id == settings.promptStyleId
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSetPromptStyle(style.id) }
                                    .testTag("prompt_style_${style.id}"),
                                color = if (selected) palette.promptUser.copy(alpha = 0.16f) else palette.background,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) palette.promptUser else palette.border
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = style.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) palette.promptUser else palette.output
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = style.preview,
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.muted,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // History & Storage
                SectionCard(title = stringResource(R.string.settings_history)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.settings_history_count, settings.commandHistory.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.muted
                        )
                        OutlinedButton(
                            onClick = onClearHistory,
                            border = BorderStroke(1.dp, palette.error.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_clear_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = null,
                                tint = palette.error
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.settings_clear_history),
                                color = palette.error
                            )
                        }
                    }
                }

                // Firebase AI Status Card
                SectionCard(
                    title = stringResource(R.string.settings_ai_status_title),
                    accentColor = palette.aiAccent,
                    icon = Icons.Filled.AutoAwesome
                ) {
                    Text(
                        text = stringResource(R.string.settings_ai_status_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.output.copy(alpha = 0.88f)
                    )
                }

                // Sandbox Info Card
                SectionCard(
                    title = stringResource(R.string.settings_environment_title),
                    accentColor = palette.info,
                    icon = Icons.Filled.Security
                ) {
                    Text(
                        text = stringResource(R.string.settings_environment_body, homePath),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    accentColor: androidx.compose.ui.graphics.Color? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    content: @Composable () -> Unit
) {
    val palette = LocalTerminalPalette.current
    Surface(
        color = palette.chrome,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, (accentColor ?: palette.border).copy(alpha = if (accentColor != null) 0.45f else 1f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (icon != null) {
                    Icon(imageVector = icon, contentDescription = null, tint = accentColor ?: palette.promptUser, modifier = Modifier.size(18.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = accentColor ?: palette.output
                )
            }
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    val palette = LocalTerminalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = palette.output)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = palette.muted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.background,
                checkedTrackColor = palette.promptUser
            ),
            modifier = Modifier.testTag(tag)
        )
    }
}
