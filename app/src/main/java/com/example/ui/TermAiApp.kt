package com.example.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.model.AppDestination
import com.example.terminal.ShellPathUtils
import com.example.ui.components.CodeEditorDialog
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.FileExplorerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TerminalScreen
import com.example.ui.theme.LocalTerminalPalette
import com.example.ui.theme.TermAiTheme
import com.example.ui.theme.paletteById

private data class NavTab(
    val destination: AppDestination,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

@Composable
fun TermAiApp(viewModel: TermAiViewModel = viewModel()) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val destination by viewModel.destination.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val activeSessionId by viewModel.activeSessionId.collectAsStateWithLifecycle()
    val commandInput by viewModel.commandInput.collectAsStateWithLifecycle()
    val ctrlActive by viewModel.ctrlActive.collectAsStateWithLifecycle()
    val altActive by viewModel.altActive.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val aiBusy by viewModel.aiBusy.collectAsStateWithLifecycle()
    val includeContext by viewModel.includeTerminalContext.collectAsStateWithLifecycle()
    val browserDir by viewModel.browserDir.collectAsStateWithLifecycle()
    val browserEntries by viewModel.browserEntries.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()

    val palette = paletteById(settings.themeId)
    val activeSession = sessions.firstOrNull { it.id == activeSessionId } ?: sessions.first()

    LaunchedEffect(Unit) {
        viewModel.toastEvent.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    BackHandler(enabled = destination != AppDestination.TERMINAL) {
        viewModel.navigateTo(AppDestination.TERMINAL)
    }

    val navTabs = listOf(
        NavTab(AppDestination.TERMINAL, R.string.nav_terminal, Icons.Filled.Terminal, Icons.Outlined.Terminal, "nav_terminal"),
        NavTab(AppDestination.AI_COPILOT, R.string.nav_ai, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_ai"),
        NavTab(AppDestination.FILES, R.string.nav_files, Icons.Filled.Folder, Icons.Outlined.Folder, "nav_files"),
        NavTab(AppDestination.SETTINGS, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
    )

    TermAiTheme(palette = palette) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
        ) {
            val useRail = maxWidth >= 700.dp

            val contentSlot: @Composable (Modifier) -> Unit = { mod ->
                when (destination) {
                    AppDestination.TERMINAL -> TerminalScreen(
                        sessions = sessions,
                        activeSession = activeSession,
                        promptPrefix = viewModel.formatPrompt(activeSession, settings.promptStyleId),
                        commandInput = commandInput,
                        settings = settings,
                        ctrlActive = ctrlActive,
                        altActive = altActive,
                        onCommandChange = viewModel::onCommandInputChange,
                        onSubmit = { viewModel.submitCommand() },
                        onRunCommand = viewModel::runCommandInTerminal,
                        onInsertCommand = viewModel::insertCommandInTerminal,
                        onSelectSession = viewModel::switchSession,
                        onCloseSession = viewModel::closeSession,
                        onNewSession = viewModel::newSession,
                        onClearSession = viewModel::clearActiveSession,
                        onTabComplete = viewModel::handleTabComplete,
                        onToggleCtrl = viewModel::toggleCtrl,
                        onToggleAlt = viewModel::toggleAlt,
                        onHistoryUp = viewModel::handleHistoryUp,
                        onHistoryDown = viewModel::handleHistoryDown,
                        onInsertToken = viewModel::insertToken,
                        onQuickAi = { viewModel.navigateTo(AppDestination.AI_COPILOT) },
                        modifier = mod
                    )
                    AppDestination.AI_COPILOT -> AiAssistantScreen(
                        messages = aiMessages,
                        isBusy = aiBusy,
                        includeContext = includeContext,
                        onToggleContext = viewModel::toggleIncludeContext,
                        onSendMessage = viewModel::sendAiMessage,
                        onClearChat = viewModel::clearAiChat,
                        onRunSnippet = viewModel::runCommandInTerminal,
                        onInsertSnippet = viewModel::insertCommandInTerminal,
                        modifier = mod
                    )
                    AppDestination.FILES -> FileExplorerScreen(
                        currentDirLabel = ShellPathUtils.displayPath(viewModel.homeDir, browserDir),
                        isAtHomeRoot = browserDir == viewModel.homeDir.canonicalPath,
                        entries = browserEntries,
                        onNavigateUp = viewModel::navigateBrowserUp,
                        onOpenEntry = viewModel::openEntry,
                        onOpenDirInTerminal = { viewModel.openDirInTerminal(browserDir) },
                        onAskAiAboutFile = viewModel::explainFileWithAi,
                        onCreateItem = viewModel::createWorkspaceItem,
                        onDeleteEntry = viewModel::deleteEntry,
                        modifier = mod
                    )
                    AppDestination.SETTINGS -> SettingsScreen(
                        settings = settings,
                        homePath = viewModel.homeDir.absolutePath,
                        onSetTheme = viewModel::setTheme,
                        onSetFontSize = viewModel::setFontSize,
                        onSetSoftWrap = viewModel::setSoftWrap,
                        onSetShowExtraKeys = viewModel::setShowExtraKeys,
                        onSetShowTimestamps = viewModel::setShowTimestamps,
                        onSetPromptStyle = viewModel::setPromptStyle,
                        onClearHistory = viewModel::clearCommandHistory,
                        modifier = mod
                    )
                }
            }

            if (useRail) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    NavigationRail(
                        containerColor = palette.chrome,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        navTabs.forEach { tab ->
                            val selected = destination == tab.destination
                            val accent = if (tab.destination == AppDestination.AI_COPILOT) palette.aiAccent else palette.promptUser
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(tab.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = accent,
                                    selectedTextColor = accent,
                                    indicatorColor = accent.copy(alpha = 0.16f),
                                    unselectedIconColor = palette.muted,
                                    unselectedTextColor = palette.muted
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        contentSlot(Modifier.fillMaxSize())
                    }
                }
            } else {
                Scaffold(
                    containerColor = palette.background,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        NavigationBar(containerColor = palette.chrome) {
                            navTabs.forEach { tab ->
                                val selected = destination == tab.destination
                                val accent = if (tab.destination == AppDestination.AI_COPILOT) palette.aiAccent else palette.promptUser
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.navigateTo(tab.destination) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = accent,
                                        selectedTextColor = accent,
                                        indicatorColor = accent.copy(alpha = 0.16f),
                                        unselectedIconColor = palette.muted,
                                        unselectedTextColor = palette.muted
                                    ),
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(innerPadding)
                    ) {
                        contentSlot(Modifier.fillMaxSize())
                    }
                }
            }

            editorState?.let { state ->
                CodeEditorDialog(
                    state = state,
                    fontSizeSp = settings.fontSizeSp,
                    onContentChange = viewModel::updateEditorContent,
                    onSave = viewModel::saveEditorContent,
                    onDismiss = viewModel::closeEditor
                )
            }
        }
    }
}
