package com.example.ai

import com.example.model.AiCodeSnippet
import kotlinx.coroutines.delay

/**
 * Placeholder implementation used when Firebase setup was declined.
 * Returns clearly labeled sample responses without calling any external API or embedding keys.
 */
class PlaceholderAiRepository : AiRepository {
    override val isLiveAiEnabled: Boolean = false

    override suspend fun ask(prompt: String, terminalContext: String?): AiResponse {
        delay(280)
        val q = prompt.lowercase().trim()
        return when {
            "large" in q || "big" in q || "size" in q -> AiResponse(
                summary = "[Sample AI Response] Live Gemini inference requires Firebase. Here is a sample command to inspect file sizes inside your sandbox:",
                snippets = listOf(
                    AiCodeSnippet("bash", "ls -la ~/scripts", "List scripts with byte sizes"),
                    AiCodeSnippet("bash", "find . -type f", "Recursively list all files")
                )
            )
            "backup" in q || "copy" in q || "archive" in q -> AiResponse(
                summary = "[Sample AI Response] Live Gemini inference requires Firebase. Here is a sample backup snippet you can run inside TermAI:",
                snippets = listOf(
                    AiCodeSnippet("bash", "mkdir -p ~/backup && cp ~/notes/todo.txt ~/backup/todo.bak", "Back up notes into ~/backup")
                )
            )
            "git" in q || "undo" in q || "commit" in q -> AiResponse(
                summary = "[Sample AI Response] Live Gemini inference requires Firebase. In a real Git environment, undo the last commit while keeping edits staged with:",
                snippets = listOf(
                    AiCodeSnippet("bash", "git reset --soft HEAD~1", "Undo last commit, preserve changes"),
                    AiCodeSnippet("bash", "git status", "Verify working tree state")
                )
            )
            "script" in q || "bash" in q || "hello" in q -> AiResponse(
                summary = "[Sample AI Response] Live Gemini inference requires Firebase. Try running the included starter script or creating a new one:",
                snippets = listOf(
                    AiCodeSnippet("bash", "sh ~/scripts/sysinfo.sh", "Run the system info script"),
                    AiCodeSnippet("bash", "echo \"echo Hello from TermAI\" > ~/scripts/greet.sh && sh ~/scripts/greet.sh", "Create and execute a sample script")
                )
            )
            "hash" in q || "sha" in q || "base64" in q || "encode" in q -> AiResponse(
                summary = "[Sample AI Response] Live Gemini inference requires Firebase. Use the built-in hash and encoding utilities:",
                snippets = listOf(
                    AiCodeSnippet("bash", "echo \"termai\" | sha256sum", "Compute SHA-256 checksum"),
                    AiCodeSnippet("bash", "echo \"hello world\" | base64", "Encode text to Base64")
                )
            )
            else -> {
                val contextNote = if (!terminalContext.isNullOrBlank()) " (terminal context attached)" else ""
                AiResponse(
                    summary = "[Sample AI Response] Firebase AI Logic is not enabled, so this is a placeholder reply for \"$prompt\"$contextNote. You can explore the built-in shell utilities with these examples:",
                    snippets = listOf(
                        AiCodeSnippet("bash", "neofetch", "Show device & sandbox system summary"),
                        AiCodeSnippet("bash", "tree ~", "Inspect your workspace directory tree"),
                        AiCodeSnippet("bash", "help", "List all available built-in commands")
                    )
                )
            }
        }
    }

    override suspend fun explainCommand(command: String): AiResponse {
        delay(220)
        val trimmed = command.trim()
        val bin = trimmed.substringBefore(" ")
        val explanation = when (bin) {
            "ls" -> "`ls` lists entries in the current directory. `-l` adds details like size/permissions and `-a` includes dotfiles."
            "grep" -> "`grep` filters lines matching a pattern. `-i` ignores case and `-n` prints line numbers."
            "find" -> "`find` walks a directory tree recursively to locate files and folders matching your filters."
            "cp" -> "`cp` copies files or directories from a source path to a destination path."
            "mv" -> "`mv` moves or renames files and directories."
            "rm" -> "`rm` removes files. `-r` removes directories recursively and `-f` skips missing-file errors."
            "cat" -> "`cat` concatenates and prints file contents to standard output."
            "sh" -> "`sh` executes each command in a shell script file sequentially inside the sandbox."
            "neofetch" -> "`neofetch` prints an ASCII logo alongside live Android device and storage metrics."
            else -> "`$bin` is parsed by the shell along with its flags and arguments. Run `man $bin` or `help` to check sandbox support."
        }
        return AiResponse(
            summary = "[Sample AI Response] Live Gemini explanations require Firebase.\n\nCommand: `$trimmed`\n$explanation",
            snippets = listOf(
                AiCodeSnippet("bash", "man $bin", "View built-in manual entry")
            )
        )
    }

    override suspend fun fixLastError(lastCommand: String, errorOutput: String): AiResponse {
        delay(240)
        val suggestion = when {
            "not found" in errorOutput.lowercase() -> AiCodeSnippet(
                "bash",
                "help",
                "Check supported built-in commands"
            )
            "no such file" in errorOutput.lowercase() -> AiCodeSnippet(
                "bash",
                "ls -la",
                "Inspect files in the current directory"
            )
            "missing" in errorOutput.lowercase() || "usage:" in errorOutput.lowercase() -> {
                val cmd = lastCommand.substringBefore(" ")
                AiCodeSnippet("bash", "man $cmd", "Check required arguments for $cmd")
            }
            else -> AiCodeSnippet("bash", "pwd && ls -la", "Confirm location and available files")
        }
        return AiResponse(
            summary = "[Sample AI Response] Firebase is required for live error debugging. Based on your last command (`$lastCommand`) and output (`$errorOutput`), try verifying paths or command syntax:",
            snippets = listOf(suggestion)
        )
    }

    override suspend fun generateScript(task: String): AiResponse {
        delay(260)
        val safeComment = task.replace("\"", "").take(60)
        val script = """
            # Sample script for: $safeComment
            echo "=== TermAI Task Runner ==="
            pwd
            date
            ls -la
        """.trimIndent()
        return AiResponse(
            summary = "[Sample AI Response] Live script generation requires Firebase. Here is a safe starter script template you can run or edit in ~/scripts/:",
            snippets = listOf(
                AiCodeSnippet("bash", script, "Starter script template"),
                AiCodeSnippet("bash", "sh ~/scripts/sysinfo.sh", "Try an existing sample script")
            )
        )
    }

    override suspend fun explainFile(fileName: String, content: String): AiResponse {
        delay(240)
        val lines = content.lines().size
        val chars = content.length
        return AiResponse(
            summary = "[Sample AI Response] Live file analysis requires Firebase. Local preview summary for `$fileName`: $lines line(s), $chars character(s). You can open or inspect it directly in the terminal:",
            snippets = listOf(
                AiCodeSnippet("bash", "cat $fileName", "Print file contents"),
                AiCodeSnippet("bash", "wc $fileName", "Count lines, words, and bytes")
            )
        )
    }
}
