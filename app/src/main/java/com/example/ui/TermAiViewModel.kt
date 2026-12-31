package com.example.ui

import android.app.Application
import android.os.Build
import android.os.StatFs
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiRepository
import com.example.ai.PlaceholderAiRepository
import com.example.data.TerminalPreferencesRepository
import com.example.model.AiMessage
import com.example.model.AppDestination
import com.example.model.LineKind
import com.example.model.PromptStyle
import com.example.model.TerminalLine
import com.example.model.TerminalSession
import com.example.model.TerminalSettings
import com.example.model.WorkspaceEntry
import com.example.terminal.ShellExecutor
import com.example.terminal.ShellPathUtils
import com.example.terminal.ShellSideEffect
import com.example.terminal.WorkspaceInitializer
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class EditorState(
    val filePath: String,
    val fileName: String,
    val content: String
)

class TermAiViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = TerminalPreferencesRepository(application.applicationContext)
    val aiRepository: AiRepository = PlaceholderAiRepository()

    val homeDir: File = File(application.applicationContext.filesDir, "home").also {
        WorkspaceInitializer.ensureHomeInitialized(it)
    }

    private val lineIdCounter = AtomicLong(1L)
    private val sessionCounter = AtomicLong(1L)
    private val aiMessageCounter = AtomicLong(1L)

    private val shellExecutor = ShellExecutor(
        homeDir = homeDir,
        lineIdProvider = { lineIdCounter.incrementAndGet() },
        deviceInfoProvider = ::collectTelemetry
    )

    val settings: StateFlow<TerminalSettings> = prefsRepo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TerminalSettings()
    )

    private val _destination = MutableStateFlow(AppDestination.TERMINAL)
    val destination: StateFlow<AppDestination> = _destination.asStateFlow()

    private val _sessions = MutableStateFlow(listOf(createInitialSession(1L)))
    val sessions: StateFlow<List<TerminalSession>> = _sessions.asStateFlow()

    private val _activeSessionId = MutableStateFlow(_sessions.value.first().id)
    val activeSessionId: StateFlow<String> = _activeSessionId.asStateFlow()

    private val _commandInput = MutableStateFlow("")
    val commandInput: StateFlow<String> = _commandInput.asStateFlow()

    private val _ctrlActive = MutableStateFlow(false)
    val ctrlActive: StateFlow<Boolean> = _ctrlActive.asStateFlow()

    private val _altActive = MutableStateFlow(false)
    val altActive: StateFlow<Boolean> = _altActive.asStateFlow()

    private var historyCursor: Int = -1

    private val _aiMessages = MutableStateFlow<List<AiMessage>>(emptyList())
    val aiMessages: StateFlow<List<AiMessage>> = _aiMessages.asStateFlow()

    private val _aiBusy = MutableStateFlow(false)
    val aiBusy: StateFlow<Boolean> = _aiBusy.asStateFlow()

    private val _includeTerminalContext = MutableStateFlow(true)
    val includeTerminalContext: StateFlow<Boolean> = _includeTerminalContext.asStateFlow()

    private val _browserDir = MutableStateFlow(homeDir.canonicalPath)
    val browserDir: StateFlow<String> = _browserDir.asStateFlow()

    private val _browserEntries = MutableStateFlow<List<WorkspaceEntry>>(emptyList())
    val browserEntries: StateFlow<List<WorkspaceEntry>> = _browserEntries.asStateFlow()

    private val _editorState = MutableStateFlow<EditorState?>(null)
    val editorState: StateFlow<EditorState?> = _editorState.asStateFlow()

    private val _toastEvent = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvent: SharedFlow<String> = _toastEvent.asSharedFlow()

    init {
        refreshBrowserDir(homeDir.canonicalPath)
    }

    fun activeSession(): TerminalSession =
        _sessions.value.firstOrNull { it.id == _activeSessionId.value } ?: _sessions.value.first()

    fun formatPrompt(session: TerminalSession, styleId: String = settings.value.promptStyleId): String {
        val rel = ShellPathUtils.displayPath(homeDir, session.cwd)
        return when (styleId) {
            PromptStyle.MINIMAL.id -> "$rel ❯"
            PromptStyle.ARROW.id -> "$"
            else -> "${session.env["USER"] ?: "termai"}@${session.env["HOSTNAME"] ?: "android"}:$rel$"
        }
    }

    fun navigateTo(dest: AppDestination) {
        _destination.value = dest
        if (dest == AppDestination.FILES) {
            refreshBrowserDir(activeSession().cwd)
        }
    }

    fun onCommandInputChange(value: String) {
        if (_ctrlActive.value && value.length == _commandInput.value.length + 1) {
            val ch = value.last().lowercaseChar()
            _ctrlActive.value = false
            handleCtrlShortcut(ch)
            return
        }
        _commandInput.value = value
        historyCursor = -1
    }

    private fun handleCtrlShortcut(ch: Char) {
        when (ch) {
            'l' -> clearActiveSession()
            'c' -> {
                val cur = _commandInput.value
                appendLines(
                    activeSession().id,
                    listOf(
                        TerminalLine(
                            id = lineIdCounter.incrementAndGet(),
                            text = "$cur^C",
                            kind = LineKind.COMMAND,
                            promptPrefix = formatPrompt(activeSession())
                        )
                    )
                )
                _commandInput.value = ""
            }
            'u' -> _commandInput.value = ""
            'a' -> _commandInput.value = _commandInput.value
            else -> _commandInput.value += "^${ch.uppercaseChar()}"
        }
    }

    fun toggleCtrl() {
        _ctrlActive.update { !it }
        if (_ctrlActive.value) _altActive.value = false
    }

    fun toggleAlt() {
        _altActive.update { !it }
        if (_altActive.value) _ctrlActive.value = false
    }

    fun insertToken(token: String) {
        _commandInput.update { it + token }
        _ctrlActive.value = false
        _altActive.value = false
    }

    fun handleTabComplete() {
        val current = _commandInput.value
        val completed = shellExecutor.autocomplete(current, activeSession().cwd)
        if (completed != null) {
            _commandInput.value = completed
        }
    }

    fun handleHistoryUp() {
        val hist = settings.value.commandHistory
        if (hist.isEmpty()) return
        historyCursor = if (historyCursor == -1) hist.lastIndex else (historyCursor - 1).coerceAtLeast(0)
        _commandInput.value = hist[historyCursor]
    }

    fun handleHistoryDown() {
        val hist = settings.value.commandHistory
        if (hist.isEmpty() || historyCursor == -1) return
        if (historyCursor >= hist.lastIndex) {
            historyCursor = -1
            _commandInput.value = ""
        } else {
            historyCursor++
            _commandInput.value = hist[historyCursor]
        }
    }

    fun submitCommand(overrideCommand: String? = null) {
        val raw = (overrideCommand ?: _commandInput.value).trim()
        if (overrideCommand == null) _commandInput.value = ""
        historyCursor = -1
        if (raw.isEmpty()) return

        val session = activeSession()
        val nowTime = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val echoLine = TerminalLine(
            id = lineIdCounter.incrementAndGet(),
            text = raw,
            kind = LineKind.COMMAND,
            promptPrefix = formatPrompt(session),
            timestamp = nowTime
        )
        appendLines(session.id, listOf(echoLine))

        viewModelScope.launch {
            prefsRepo.addHistoryCommand(raw)
            val result = withContext(Dispatchers.IO) {
                shellExecutor.execute(
                    rawInput = raw,
                    cwd = session.cwd,
                    env = session.env,
                    aliases = session.aliases,
                    installedPackages = settings.value.installedPackages,
                    history = settings.value.commandHistory + raw
                )
            }

            _sessions.update { list ->
                list.map { s ->
                    if (s.id != session.id) s
                    else s.copy(
                        cwd = result.newCwd,
                        env = result.newEnv,
                        aliases = result.newAliases,
                        lastCommand = raw,
                        lastError = if (result.exitCode != 0) result.errorSummary else s.lastError,
                        lastExitCode = result.exitCode,
                        lines = if (result.sideEffects.any { it is ShellSideEffect.ClearScreen }) {
                            emptyList()
                        } else {
                            (s.lines + result.lines).takeLast(500)
                        }
                    )
                }
            }

            refreshBrowserDir(result.newCwd)

            for (effect in result.sideEffects) {
                when (effect) {
                    is ShellSideEffect.ClearScreen -> Unit
                    is ShellSideEffect.OpenEditor -> openFileEditor(effect.file)
                    is ShellSideEffect.AskAi -> runInlineAi(session.id) { aiRepository.ask(effect.prompt, buildContextSnippet()) }
                    is ShellSideEffect.ExplainCommand -> runInlineAi(session.id) { aiRepository.explainCommand(effect.command) }
                    is ShellSideEffect.FixLastError -> {
                        val cur = activeSession()
                        val lastErr = cur.lastError
                        val lastCmd = cur.lastCommand ?: raw
                        if (lastErr.isNullOrBlank()) {
                            appendLines(
                                session.id,
                                listOf(TerminalLine(lineIdCounter.incrementAndGet(), "No previous error recorded in this session.", LineKind.INFO))
                            )
                        } else {
                            runInlineAi(session.id) { aiRepository.fixLastError(lastCmd, lastErr) }
                        }
                    }
                    is ShellSideEffect.GenerateScript -> runInlineAi(session.id) { aiRepository.generateScript(effect.task) }
                    is ShellSideEffect.UpdatePackages -> prefsRepo.setInstalledPackages(effect.packages)
                    is ShellSideEffect.ShowHistory -> Unit
                }
            }
        }
    }

    private fun runInlineAi(sessionId: String, block: suspend () -> com.example.ai.AiResponse) {
        viewModelScope.launch {
            appendLines(
                sessionId,
                listOf(TerminalLine(lineIdCounter.incrementAndGet(), "✦ TermAI thinking… (sample mode — Firebase required)", LineKind.AI_HEADER))
            )
            val response = block()
            val aiLines = mutableListOf<TerminalLine>()
            aiLines += TerminalLine(
                id = lineIdCounter.incrementAndGet(),
                text = response.summary,
                kind = LineKind.AI_BODY
            )
            response.snippets.forEach { snippet ->
                aiLines += TerminalLine(
                    id = lineIdCounter.incrementAndGet(),
                    text = snippet.code,
                    kind = LineKind.AI_COMMAND,
                    actionCommand = snippet.code
                )
            }
            appendLines(sessionId, aiLines)
        }
    }

    fun runCommandInTerminal(command: String) {
        _destination.value = AppDestination.TERMINAL
        val singleLine = command.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .joinToString(" && ")
        if (singleLine.isNotEmpty()) submitCommand(singleLine)
    }

    fun insertCommandInTerminal(command: String) {
        val singleLine = command.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .joinToString(" && ")
        _commandInput.value = singleLine
        _destination.value = AppDestination.TERMINAL
    }

    fun newSession() {
        val num = sessionCounter.incrementAndGet()
        val session = createInitialSession(num)
        _sessions.update { it + session }
        _activeSessionId.value = session.id
    }

    fun switchSession(sessionId: String) {
        if (_sessions.value.any { it.id == sessionId }) {
            _activeSessionId.value = sessionId
        }
    }

    fun closeSession(sessionId: String) {
        val currentList = _sessions.value
        if (currentList.size <= 1) {
            clearActiveSession()
            return
        }
        val remaining = currentList.filterNot { it.id == sessionId }
        _sessions.value = remaining
        if (_activeSessionId.value == sessionId) {
            _activeSessionId.value = remaining.last().id
        }
    }

    fun clearActiveSession() {
        val id = activeSession().id
        _sessions.update { list ->
            list.map { if (it.id == id) it.copy(lines = emptyList()) else it }
        }
    }

    // AI Copilot Chat
    fun toggleIncludeContext() {
        _includeTerminalContext.update { !it }
    }

    fun sendAiMessage(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _aiBusy.value) return
        val ctx = if (_includeTerminalContext.value) buildContextSnippet() else null

        _aiMessages.update {
            it + AiMessage(
                id = aiMessageCounter.incrementAndGet(),
                isUser = true,
                text = clean,
                isSample = false,
                attachedContext = if (ctx != null) "cwd: ${ShellPathUtils.displayPath(homeDir, activeSession().cwd)}" else null
            )
        }
        _aiBusy.value = true

        viewModelScope.launch {
            val response = when {
                clean.equals("Fix last error", ignoreCase = true) -> {
                    val s = activeSession()
                    aiRepository.fixLastError(s.lastCommand ?: "(none)", s.lastError ?: "No recent error")
                }
                else -> aiRepository.ask(clean, ctx)
            }
            _aiMessages.update {
                it + AiMessage(
                    id = aiMessageCounter.incrementAndGet(),
                    isUser = false,
                    text = response.summary,
                    snippets = response.snippets,
                    isSample = response.isSample
                )
            }
            _aiBusy.value = false
        }
    }

    fun clearAiChat() {
        _aiMessages.value = emptyList()
    }

    fun explainFileWithAi(entry: WorkspaceEntry) {
        viewModelScope.launch {
            val content = withContext(Dispatchers.IO) {
                runCatching { File(entry.absolutePath).readText().take(4000) }.getOrDefault("")
            }
            _destination.value = AppDestination.AI_COPILOT
            _aiMessages.update {
                it + AiMessage(
                    id = aiMessageCounter.incrementAndGet(),
                    isUser = true,
                    text = "Explain ${entry.relativePath}",
                    isSample = false
                )
            }
            _aiBusy.value = true
            val response = aiRepository.explainFile(entry.relativePath, content)
            _aiMessages.update {
                it + AiMessage(
                    id = aiMessageCounter.incrementAndGet(),
                    isUser = false,
                    text = response.summary,
                    snippets = response.snippets,
                    isSample = response.isSample
                )
            }
            _aiBusy.value = false
        }
    }

    // Files & Built-in Editor
    fun refreshBrowserDir(path: String = _browserDir.value) {
        viewModelScope.launch(Dispatchers.IO) {
            val resolved = ShellPathUtils.normalizeAndResolve(homeDir, path, ".")
            val items = resolved.listFiles()
                ?.filter { it.name != ".termai_initialized" }
                ?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
                ?.map { f ->
                    WorkspaceEntry(
                        name = f.name,
                        absolutePath = f.canonicalPath,
                        relativePath = ShellPathUtils.displayPath(homeDir, f.canonicalPath),
                        isDirectory = f.isDirectory,
                        sizeBytes = if (f.isDirectory) 0L else f.length(),
                        lastModifiedMs = f.lastModified(),
                        isExecutable = f.name.endsWith(".sh")
                    )
                }.orEmpty()
            _browserDir.value = resolved.canonicalPath
            _browserEntries.value = items
        }
    }

    fun openEntry(entry: WorkspaceEntry) {
        if (entry.isDirectory) {
            refreshBrowserDir(entry.absolutePath)
        } else {
            openFileEditor(File(entry.absolutePath))
        }
    }

    fun navigateBrowserUp() {
        val current = File(_browserDir.value).canonicalFile
        if (current.path == homeDir.canonicalPath) return
        val parent = current.parentFile ?: homeDir
        refreshBrowserDir(parent.canonicalPath)
    }

    fun openDirInTerminal(path: String) {
        val id = activeSession().id
        val resolved = ShellPathUtils.normalizeAndResolve(homeDir, path, ".")
        _sessions.update { list ->
            list.map { if (it.id == id) it.copy(cwd = resolved.canonicalPath) else it }
        }
        _destination.value = AppDestination.TERMINAL
    }

    fun createWorkspaceItem(name: String, isDirectory: Boolean) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val target = ShellPathUtils.normalizeAndResolve(homeDir, _browserDir.value, clean)
            if (isDirectory) {
                target.mkdirs()
            } else {
                target.parentFile?.mkdirs()
                if (!target.exists()) target.createNewFile()
            }
            refreshBrowserDir(_browserDir.value)
        }
    }

    fun deleteEntry(entry: WorkspaceEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            val f = File(entry.absolutePath).canonicalFile
            if (f.path != homeDir.canonicalPath) {
                f.deleteRecursively()
                refreshBrowserDir(_browserDir.value)
            }
        }
    }

    private fun openFileEditor(file: File) {
        viewModelScope.launch(Dispatchers.IO) {
            val content = runCatching { file.readText() }.getOrDefault("")
            _editorState.value = EditorState(
                filePath = file.canonicalPath,
                fileName = file.name,
                content = content
            )
        }
    }

    fun updateEditorContent(content: String) {
        _editorState.update { it?.copy(content = content) }
    }

    fun saveEditorContent() {
        val state = _editorState.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { File(state.filePath).writeText(state.content) }
            refreshBrowserDir(_browserDir.value)
            _editorState.value = null
            _toastEvent.tryEmit("Saved ${state.fileName}")
        }
    }

    fun closeEditor() {
        _editorState.value = null
    }

    // Settings
    fun setTheme(id: String) = viewModelScope.launch { prefsRepo.setTheme(id) }
    fun setFontSize(sizeSp: Int) = viewModelScope.launch { prefsRepo.setFontSize(sizeSp) }
    fun setSoftWrap(enabled: Boolean) = viewModelScope.launch { prefsRepo.setSoftWrap(enabled) }
    fun setShowExtraKeys(enabled: Boolean) = viewModelScope.launch { prefsRepo.setShowExtraKeys(enabled) }
    fun setShowTimestamps(enabled: Boolean) = viewModelScope.launch { prefsRepo.setShowTimestamps(enabled) }
    fun setPromptStyle(id: String) = viewModelScope.launch { prefsRepo.setPromptStyle(id) }
    fun clearCommandHistory() = viewModelScope.launch {
        prefsRepo.clearHistory()
        _toastEvent.tryEmit("Command history cleared")
    }

    private fun buildContextSnippet(): String {
        val s = activeSession()
        val recent = s.lines.takeLast(8).joinToString("\n") { it.text }
        return "cwd=${ShellPathUtils.displayPath(homeDir, s.cwd)}\nlastError=${s.lastError.orEmpty()}\nrecent:\n$recent"
    }

    private fun appendLines(sessionId: String, newLines: List<TerminalLine>) {
        if (newLines.isEmpty()) return
        _sessions.update { list ->
            list.map { s ->
                if (s.id != sessionId) s
                else s.copy(lines = (s.lines + newLines).takeLast(500))
            }
        }
    }

    private fun createInitialSession(index: Long): TerminalSession {
        val id = UUID.randomUUID().toString()
        val homePath = homeDir.canonicalPath
        val env = mapOf(
            "USER" to "termai",
            "HOSTNAME" to "android",
            "HOME" to homePath,
            "SHELL" to "/data/data/termai/usr/bin/termai-sh",
            "TERM" to "xterm-256color",
            "LANG" to Locale.getDefault().toLanguageTag()
        )
        val banner = listOf(
            TerminalLine(
                id = lineIdCounter.incrementAndGet(),
                text = "Welcome to TermAI v1.0  (sandboxed terminal)",
                kind = LineKind.BANNER
            ),
            TerminalLine(
                id = lineIdCounter.incrementAndGet(),
                text = "Type 'help' for Unix commands, 'neofetch' for device info, or 'ai <prompt>'.",
                kind = LineKind.INFO
            ),
            TerminalLine(
                id = lineIdCounter.incrementAndGet(),
                text = "AI mode: Sample responses (Firebase required for live Gemini).",
                kind = LineKind.AI_HEADER
            )
        )
        return TerminalSession(
            id = id,
            title = "bash-$index",
            cwd = homePath,
            env = env,
            aliases = mapOf("ll" to "ls -la", "la" to "ls -a"),
            lines = banner
        )
    }

    private fun collectTelemetry(): ShellExecutor.DeviceTelemetry {
        val stats = runCatching { StatFs(homeDir.absolutePath) }.getOrNull()
        return ShellExecutor.DeviceTelemetry(
            model = Build.MODEL ?: "Android",
            manufacturer = Build.MANUFACTURER ?: "Generic",
            androidRelease = Build.VERSION.RELEASE ?: "14",
            sdkInt = Build.VERSION.SDK_INT,
            abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a",
            freeBytes = stats?.availableBytes ?: 0L,
            totalBytes = stats?.totalBytes ?: 0L
        )
    }
}
