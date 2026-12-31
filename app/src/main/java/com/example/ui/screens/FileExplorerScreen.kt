package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.WorkspaceEntry
import com.example.terminal.ShellPathUtils
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTerminalPalette

@Composable
fun FileExplorerScreen(
    currentDirLabel: String,
    isAtHomeRoot: Boolean,
    entries: List<WorkspaceEntry>,
    onNavigateUp: () -> Unit,
    onOpenEntry: (WorkspaceEntry) -> Unit,
    onOpenDirInTerminal: () -> Unit,
    onAskAiAboutFile: (WorkspaceEntry) -> Unit,
    onCreateItem: (name: String, isDir: Boolean) -> Unit,
    onDeleteEntry: (WorkspaceEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTerminalPalette.current
    var showCreateDialog by remember { mutableStateOf<Boolean?>(null) } // true=dir, false=file
    var newItemName by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        Surface(color = palette.chrome, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    if (!isAtHomeRoot) {
                        IconButton(
                            onClick = onNavigateUp,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("files_up_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.desc_back),
                                tint = palette.output
                            )
                        }
                    } else {
                        Spacer(Modifier.width(8.dp))
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.files_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.output
                        )
                        Text(
                            text = currentDirLabel,
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.promptPath,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row {
                    IconButton(
                        onClick = onOpenDirInTerminal,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("files_open_terminal_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Terminal,
                            contentDescription = stringResource(R.string.action_open_terminal),
                            tint = palette.promptUser
                        )
                    }
                    IconButton(
                        onClick = {
                            newItemName = ""
                            showCreateDialog = false
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("files_new_file_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NoteAdd,
                            contentDescription = stringResource(R.string.label_new_file),
                            tint = palette.info
                        )
                    }
                    IconButton(
                        onClick = {
                            newItemName = ""
                            showCreateDialog = true
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("files_new_folder_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CreateNewFolder,
                            contentDescription = stringResource(R.string.label_new_folder),
                            tint = palette.warning
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = palette.border)

        if (entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Folder,
                        contentDescription = null,
                        tint = palette.muted,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = stringResource(R.string.label_empty_dir),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.output
                    )
                    Text(
                        text = stringResource(R.string.label_empty_dir_tip),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(items = entries, key = { it.absolutePath }) { entry ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenEntry(entry) }
                            .testTag("file_row_${entry.name}"),
                        color = palette.chrome,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (entry.isDirectory) Icons.Filled.Folder else Icons.Filled.Description,
                                contentDescription = stringResource(
                                    if (entry.isDirectory) R.string.desc_folder_icon else R.string.desc_file_icon
                                ),
                                tint = when {
                                    entry.isDirectory -> palette.directory
                                    entry.isExecutable -> palette.executable
                                    else -> palette.output
                                },
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (entry.isDirectory) "${entry.name}/" else entry.name,
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = when {
                                        entry.isDirectory -> palette.directory
                                        entry.isExecutable -> palette.executable
                                        else -> palette.output
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        if (!entry.isDirectory) {
                                            append(ShellPathUtils.formatSize(entry.sizeBytes))
                                            append(" • ")
                                        }
                                        append(ShellPathUtils.formatDate(entry.lastModifiedMs))
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.muted
                                )
                            }

                            if (!entry.isDirectory) {
                                IconButton(
                                    onClick = { onAskAiAboutFile(entry) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("file_ai_${entry.name}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = stringResource(R.string.action_ask_ai_file),
                                        tint = palette.aiAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onDeleteEntry(entry) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("file_delete_${entry.name}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = palette.error.copy(alpha = 0.85f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog != null) {
        val isDir = showCreateDialog == true
        AlertDialog(
            onDismissRequest = { showCreateDialog = null },
            containerColor = palette.chrome,
            title = {
                Text(
                    text = stringResource(if (isDir) R.string.label_new_folder else R.string.label_new_file),
                    color = palette.output
                )
            },
            text = {
                OutlinedTextField(
                    value = newItemName,
                    onValueChange = { newItemName = it },
                    label = { Text(stringResource(R.string.label_file_name)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_item_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newItemName.isNotBlank()) {
                            onCreateItem(newItemName, isDir)
                            showCreateDialog = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.promptUser,
                        contentColor = palette.background
                    ),
                    modifier = Modifier.testTag("create_item_confirm_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.action_create))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = null }) {
                    Text(stringResource(R.string.action_cancel), color = palette.muted)
                }
            }
        )
    }
}
