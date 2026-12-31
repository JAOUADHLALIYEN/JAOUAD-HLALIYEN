package com.example.model

enum class AppDestination {
    TERMINAL,
    AI_COPILOT,
    FILES,
    SETTINGS
}

enum class PromptStyle(val id: String, val label: String, val preview: String) {
    FULL("full", "Full", "termai@android:~$"),
    MINIMAL("minimal", "Minimal", "~ ❯"),
    ARROW("arrow", "Classic", "$")
}

enum class LineKind {
    BANNER,
    COMMAND,
    OUTPUT,
    ERROR,
    INFO,
    SUCCESS,
    WARNING,
    AI_HEADER,
    AI_BODY,
    AI_COMMAND
}

data class TerminalLine(
    val id: Long,
    val text: String,
    val kind: LineKind = LineKind.OUTPUT,
    val promptPrefix: String = "",
    val timestamp: String = "",
    val actionCommand: String? = null
)

data class TerminalSession(
    val id: String,
    val title: String,
    val cwd: String,
    val env: Map<String, String>,
    val aliases: Map<String, String>,
    val lines: List<TerminalLine>,
    val lastCommand: String? = null,
    val lastError: String? = null,
    val lastExitCode: Int = 0
)

data class AiCodeSnippet(
    val language: String,
    val code: String,
    val description: String? = null
)

data class AiMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val snippets: List<AiCodeSnippet> = emptyList(),
    val isSample: Boolean = true,
    val attachedContext: String? = null
)

data class WorkspaceEntry(
    val name: String,
    val absolutePath: String,
    val relativePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val isExecutable: Boolean
)

data class TerminalSettings(
    val themeId: String = "obsidian",
    val fontSizeSp: Int = 13,
    val softWrap: Boolean = true,
    val showExtraKeys: Boolean = true,
    val showTimestamps: Boolean = false,
    val promptStyleId: String = PromptStyle.FULL.id,
    val installedPackages: Set<String> = setOf("coreutils", "grep", "textutils", "hashutils", "termai-cli"),
    val commandHistory: List<String> = emptyList()
)

data class SandboxPackage(
    val name: String,
    val version: String,
    val category: String,
    val description: String
)
