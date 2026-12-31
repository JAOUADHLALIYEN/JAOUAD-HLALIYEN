package com.example.terminal

import com.example.model.SandboxPackage
import java.io.File

object WorkspaceInitializer {

    val catalog: List<SandboxPackage> = listOf(
        SandboxPackage("coreutils", "9.5", "system", "ls, cd, pwd, cp, mv, rm, mkdir, touch, cat, echo, head, tail"),
        SandboxPackage("grep", "3.11", "text", "Pattern matching with -i and -n support"),
        SandboxPackage("textutils", "2.4", "text", "wc, sort, uniq, cut, rev, tr, tee"),
        SandboxPackage("hashutils", "1.8", "security", "sha256sum, md5sum, base64 encode/decode"),
        SandboxPackage("termai-cli", "1.0", "ai", "Built-in ai, explain, fix, and gen shell helpers"),
        SandboxPackage("jq-lite", "0.9", "data", "Pretty-print and inspect JSON files with `json`"),
        SandboxPackage("tree", "2.1", "files", "Recursive directory tree visualization"),
        SandboxPackage("neofetch", "7.1", "info", "ASCII system info card with device telemetry"),
        SandboxPackage("calc", "1.4", "math", "Arithmetic evaluator for shell expressions"),
        SandboxPackage("net-info", "1.1", "system", "Simulated network status note inside sandbox")
    )

    fun ensureHomeInitialized(homeDir: File) {
        if (!homeDir.exists()) {
            homeDir.mkdirs()
        }
        val scriptsDir = File(homeDir, "scripts")
        val notesDir = File(homeDir, "notes")
        val projectsDir = File(homeDir, "projects")
        val marker = File(homeDir, ".termai_initialized")

        if (marker.exists()) return

        scriptsDir.mkdirs()
        notesDir.mkdirs()
        projectsDir.mkdirs()

        File(homeDir, "README.md").writeText(
            """
            # TermAI Sandbox Workspace

            Welcome to TermAI — an Android terminal workspace with an integrated AI assistant.

            ## Quick Commands
            - `ls -la`          List files and sizes
            - `tree ~`          Inspect workspace structure
            - `neofetch`        Show Android device info
            - `sh ~/scripts/sysinfo.sh`  Run a starter script
            - `ai <question>`   Ask the AI assistant (sample mode until Firebase is enabled)
            - `explain <cmd>`   Break down a command
            - `fix`             Suggest a fix for the last failed command
            - `pkg search`      Browse sandbox utility modules
            """.trimIndent() + "\n"
        )

        File(scriptsDir, "hello.sh").writeText(
            """
            # Starter greeting script
            echo "Hello from TermAI!"
            echo "Home directory: ${'$'}HOME"
            date
            """.trimIndent() + "\n"
        )

        File(scriptsDir, "sysinfo.sh").writeText(
            """
            # Quick workspace & device diagnostics
            echo "=== TermAI System Check ==="
            whoami
            uname -a
            df
            ls -la ~
            """.trimIndent() + "\n"
        )

        File(notesDir, "todo.txt").writeText(
            """
            [x] Launch TermAI terminal workspace
            [ ] Try piping commands: cat ~/README.md | grep -i script
            [ ] Edit a file in the Files tab or run: edit ~/notes/todo.txt
            [ ] Run: ai find large files
            """.trimIndent() + "\n"
        )

        File(projectsDir, "config.json").writeText(
            """
            {"app":"TermAI","shell":"termai-sh","mode":"sandbox","theme":"obsidian","features":["tabs","extra-keys","pipes","file-editor","ai-copilot"]}
            """.trimIndent() + "\n"
        )

        marker.writeText("1\n")
    }
}
