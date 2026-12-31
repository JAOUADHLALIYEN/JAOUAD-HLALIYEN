package com.example.ai

import com.example.model.AiCodeSnippet

data class AiResponse(
    val summary: String,
    val snippets: List<AiCodeSnippet> = emptyList(),
    val isSample: Boolean = true
)

interface AiRepository {
    val isLiveAiEnabled: Boolean

    suspend fun ask(prompt: String, terminalContext: String? = null): AiResponse

    suspend fun explainCommand(command: String): AiResponse

    suspend fun fixLastError(lastCommand: String, errorOutput: String): AiResponse

    suspend fun generateScript(task: String): AiResponse

    suspend fun explainFile(fileName: String, content: String): AiResponse
}
