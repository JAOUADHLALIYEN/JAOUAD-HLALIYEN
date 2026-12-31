package com.example.terminal

import android.os.Build
import com.example.model.LineKind
import com.example.model.TerminalLine
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

sealed interface ShellSideEffect {
    data object ClearScreen : ShellSideEffect
    data class OpenEditor(val file: File) : ShellSideEffect
    data class AskAi(val prompt: String) : ShellSideEffect
    data class ExplainCommand(val command: String) : ShellSideEffect
    data object FixLastError : ShellSideEffect
    data class GenerateScript(val task: String) : ShellSideEffect
    data class UpdatePackages(val packages: Set<String>) : ShellSideEffect
    data object ShowHistory : ShellSideEffect
}

data class ShellExecutionResult(
    val lines: List<TerminalLine>,
    val newCwd: String,
    val newEnv: Map<String, String>,
    val newAliases: Map<String, String>,
    val exitCode: Int,
    val errorSummary: String? = null,
    val sideEffects: List<ShellSideEffect> = emptyList()
)

class ShellExecutor(
    private val homeDir: File,
    private val lineIdProvider: () -> Long,
    private val deviceInfoProvider: () -> DeviceTelemetry = { defaultTelemetry() }
) {

    data class DeviceTelemetry(
        val model: String,
        val manufacturer: String,
        val androidRelease: String,
        val sdkInt: Int,
        val abi: String,
        val freeBytes: Long,
        val totalBytes: Long
    )

    companion object {
        val ALL_COMMANDS: List<String> = listOf(
            "help", "man", "clear", "cls", "reset",
            "ls", "cd", "pwd", "mkdir", "touch", "cat", "head", "tail",
            "rm", "cp", "mv", "echo", "tee", "find", "tree", "wc",
            "grep", "sort", "uniq", "cut", "rev", "tr", "stat",
            "edit", "nano", "sh", "json",
            "whoami", "hostname", "uname", "date", "env", "export", "unset",
            "alias", "which", "history", "df", "id", "ps", "neofetch",
            "base64", "sha256sum", "md5sum", "calc", "expr", "seq", "true", "false",
            "pkg", "apt",
            "ai", "explain", "fix", "gen"
        )

        fun defaultTelemetry(): DeviceTelemetry = DeviceTelemetry(
            model = Build.MODEL ?: "Android",
            manufacturer = Build.MANUFACTURER ?: "Generic",
            androidRelease = Build.VERSION.RELEASE ?: "14",
            sdkInt = Build.VERSION.SDK_INT,
            abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a",
            freeBytes = 0L,
            totalBytes = 0L
        )
    }

    fun execute(
        rawInput: String,
        cwd: String,
        env: Map<String, String>,
        aliases: Map<String, String>,
        installedPackages: Set<String>,
        history: List<String>
    ): ShellExecutionResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return ShellExecutionResult(emptyList(), cwd, env, aliases, exitCode = 0)
        }

        val outLines = mutableListOf<TerminalLine>()
        val effects = mutableListOf<ShellSideEffect>()
        var currentCwd = cwd
        var currentEnv = env.toMutableMap()
        var currentAliases = aliases.toMutableMap()
        var lastCode = 0
        var lastErr: String? = null
        var currentPkgs = installedPackages.toMutableSet()

        val statements = splitTopLevel(trimmed)
        for ((operator, stmt) in statements) {
            if (operator == "&&" && lastCode != 0) continue
            val res = runPipeline(stmt.trim(), currentCwd, currentEnv, currentAliases, currentPkgs, history)
            outLines += res.lines
            effects += res.sideEffects
            currentCwd = res.newCwd
            currentEnv = res.newEnv.toMutableMap()
            currentAliases = res.newAliases.toMutableMap()
            res.sideEffects.filterIsInstance<ShellSideEffect.UpdatePackages>().forEach {
                currentPkgs = it.packages.toMutableSet()
            }
            lastCode = res.exitCode
            if (res.exitCode != 0 && !res.errorSummary.isNullOrBlank()) {
                lastErr = res.errorSummary
            }
        }

        return ShellExecutionResult(
            lines = outLines,
            newCwd = currentCwd,
            newEnv = currentEnv,
            newAliases = currentAliases,
            exitCode = lastCode,
            errorSummary = lastErr,
            sideEffects = effects
        )
    }

    fun autocomplete(currentInput: String, cwd: String): String? {
        val trimmedStart = currentInput.trimStart()
        val parts = trimmedStart.split(Regex("\\s+"))
        if (parts.isEmpty()) return null

        val lastToken = if (currentInput.endsWith(" ")) "" else parts.last()
        val isFirstWord = parts.size == 1 && !currentInput.endsWith(" ")

        return if (isFirstWord) {
            val match = ALL_COMMANDS.firstOrNull { it.startsWith(lastToken) && it != lastToken }
                ?: ALL_COMMANDS.firstOrNull { it.startsWith(lastToken) }
            match
        } else {
            val dirPart = if (lastToken.contains("/")) lastToken.substringBeforeLast("/") else ""
            val namePrefix = if (lastToken.contains("/")) lastToken.substringAfterLast("/") else lastToken
            val searchDir = if (dirPart.isEmpty()) File(cwd) else ShellPathUtils.normalizeAndResolve(homeDir, cwd, dirPart)
            val candidate = searchDir.listFiles()
                ?.sortedBy { it.name.lowercase() }
                ?.firstOrNull { it.name.startsWith(namePrefix) }
                ?: return null
            val replacement = buildString {
                if (dirPart.isNotEmpty()) append(dirPart).append("/")
                append(candidate.name)
                if (candidate.isDirectory) append("/")
            }
            currentInput.dropLast(lastToken.length) + replacement
        }
    }

    private fun runPipeline(
        statement: String,
        cwd: String,
        env: Map<String, String>,
        aliases: Map<String, String>,
        installedPackages: Set<String>,
        history: List<String>
    ): ShellExecutionResult {
        if (statement.isEmpty()) return ShellExecutionResult(emptyList(), cwd, env, aliases, 0)

        // Check output redirection (> or >>) outside quotes
        val redirectSplit = splitRedirection(statement)
        val pipelineStr = redirectSplit.command
        val redirectTarget = redirectSplit.targetFile
        val redirectAppend = redirectSplit.append

        val stages = splitByCharOutsideQuotes(pipelineStr, '|')
        var stdin = ""
        var curCwd = cwd
        var curEnv = env
        var curAliases = aliases
        var curPkgs = installedPackages
        val allEffects = mutableListOf<ShellSideEffect>()
        var lastExit = 0
        var lastErr: String? = null
        val collectedLines = mutableListOf<TerminalLine>()

        for ((index, rawStage) in stages.withIndex()) {
            val isLast = index == stages.lastIndex
            val stageResult = runSingleCommand(
                rawStage.trim(),
                stdin = stdin,
                cwd = curCwd,
                env = curEnv,
                aliases = curAliases,
                installedPackages = curPkgs,
                history = history
            )
            curCwd = stageResult.newCwd
            curEnv = stageResult.newEnv
            curAliases = stageResult.newAliases
            stageResult.sideEffects.filterIsInstance<ShellSideEffect.UpdatePackages>().forEach {
                curPkgs = it.packages
            }
            allEffects += stageResult.sideEffects
            lastExit = stageResult.exitCode
            if (stageResult.exitCode != 0) lastErr = stageResult.errorSummary

            if (!isLast) {
                stdin = stageResult.lines
                    .filter { it.kind != LineKind.ERROR }
                    .joinToString("\n") { it.text }
            } else {
                collectedLines += stageResult.lines
            }
        }

        if (redirectTarget != null) {
            val file = ShellPathUtils.normalizeAndResolve(homeDir, curCwd, redirectTarget)
            file.parentFile?.mkdirs()
            val textToWrite = collectedLines
                .filter { it.kind != LineKind.ERROR }
                .joinToString("\n") { it.text }
                .let { if (it.isEmpty()) "" else "$it\n" }
            if (redirectAppend) file.appendText(textToWrite) else file.writeText(textToWrite)
            val errorsOnly = collectedLines.filter { it.kind == LineKind.ERROR }
            return ShellExecutionResult(errorsOnly, curCwd, curEnv, curAliases, lastExit, lastErr, allEffects)
        }

        return ShellExecutionResult(collectedLines, curCwd, curEnv, curAliases, lastExit, lastErr, allEffects)
    }

    private fun runSingleCommand(
        rawCommand: String,
        stdin: String,
        cwd: String,
        env: Map<String, String>,
        aliases: Map<String, String>,
        installedPackages: Set<String>,
        history: List<String>
    ): ShellExecutionResult {
        val tokens = tokenize(rawCommand, env)
        if (tokens.isEmpty()) return ShellExecutionResult(emptyList(), cwd, env, aliases, 0)

        var cmd = tokens[0]
        var args = tokens.drop(1)

        // Expand simple alias once
        aliases[cmd]?.let { aliased ->
            val aliasTokens = tokenize(aliased, env)
            if (aliasTokens.isNotEmpty()) {
                cmd = aliasTokens[0]
                args = aliasTokens.drop(1) + args
            }
        }

        val lines = mutableListOf<TerminalLine>()
        val effects = mutableListOf<ShellSideEffect>()
        var newCwd = cwd
        var newEnv = env
        var newAliases = aliases
        var exitCode = 0
        var errMsg: String? = null

        fun emit(text: String, kind: LineKind = LineKind.OUTPUT) {
            lines += TerminalLine(id = lineIdProvider(), text = text, kind = kind)
        }

        fun fail(msg: String, code: Int = 1) {
            emit(msg, LineKind.ERROR)
            exitCode = code
            errMsg = msg
        }

        when (cmd) {
            "clear", "cls", "reset" -> {
                effects += ShellSideEffect.ClearScreen
            }

            "pwd" -> emit(ShellPathUtils.displayPath(homeDir, cwd))

            "whoami" -> emit(env["USER"] ?: "termai")

            "hostname" -> emit(env["HOSTNAME"] ?: "android")

            "id" -> emit("uid=10241(termai) gid=10241(termai) groups=10241(termai),sandbox")

            "uname" -> {
                val t = deviceInfoProvider()
                if (args.contains("-a")) {
                    emit("Linux ${env["HOSTNAME"] ?: "android"} ${t.androidRelease} #1 Android SDK ${t.sdkInt} ${t.abi} TermAI")
                } else {
                    emit("Linux")
                }
            }

            "date" -> {
                val fmt = SimpleDateFormat("EEE MMM dd HH:mm:ss z yyyy", Locale.US)
                emit(fmt.format(Date()))
            }

            "echo" -> {
                val noNewline = args.firstOrNull() == "-n"
                val text = (if (noNewline) args.drop(1) else args).joinToString(" ")
                emit(text)
            }

            "true" -> exitCode = 0
            "false" -> exitCode = 1

            "env" -> {
                env.toSortedMap().forEach { (k, v) -> emit("$k=$v") }
            }

            "export" -> {
                if (args.isEmpty()) {
                    env.toSortedMap().forEach { (k, v) -> emit("export $k=\"$v\"") }
                } else {
                    val m = env.toMutableMap()
                    args.forEach { arg ->
                        if (arg.contains("=")) {
                            val k = arg.substringBefore("=")
                            val v = arg.substringAfter("=")
                            m[k] = v
                        }
                    }
                    newEnv = m
                }
            }

            "unset" -> {
                val m = env.toMutableMap()
                args.forEach { m.remove(it) }
                newEnv = m
            }

            "alias" -> {
                if (args.isEmpty()) {
                    aliases.forEach { (k, v) -> emit("alias $k='$v'") }
                } else {
                    val m = aliases.toMutableMap()
                    args.forEach { arg ->
                        if (arg.contains("=")) {
                            m[arg.substringBefore("=")] = arg.substringAfter("=")
                        }
                    }
                    newAliases = m
                }
            }

            "which" -> {
                val target = args.firstOrNull()
                if (target == null) {
                    fail("usage: which <command>")
                } else if (target in ALL_COMMANDS) {
                    emit("/data/data/termai/usr/bin/$target")
                } else {
                    fail("which: $target not found")
                }
            }

            "history" -> {
                if (history.isEmpty()) {
                    emit("(no saved commands yet)", LineKind.INFO)
                } else {
                    history.forEachIndexed { i, h -> emit("${(i + 1).toString().padStart(4)}  $h") }
                }
            }

            "cd" -> {
                val target = args.firstOrNull() ?: "~"
                val dest = ShellPathUtils.normalizeAndResolve(homeDir, cwd, target)
                when {
                    !dest.exists() -> fail("cd: $target: No such file or directory")
                    !dest.isDirectory -> fail("cd: $target: Not a directory")
                    else -> newCwd = dest.canonicalPath
                }
            }

            "ls" -> {
                val flags = args.filter { it.startsWith("-") }.joinToString("")
                val showAll = 'a' in flags
                val longFmt = 'l' in flags
                val pathArg = args.firstOrNull { !it.startsWith("-") }
                val target = if (pathArg != null) ShellPathUtils.normalizeAndResolve(homeDir, cwd, pathArg) else File(cwd)
                if (!target.exists()) {
                    fail("ls: cannot access '${pathArg ?: "."}': No such file or directory")
                } else if (target.isFile) {
                    emit(if (longFmt) formatLongEntry(target) else target.name)
                } else {
                    val entries = target.listFiles()
                        ?.filter { showAll || !it.name.startsWith(".") }
                        ?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
                        .orEmpty()
                    if (longFmt) {
                        emit("total ${entries.size}", LineKind.INFO)
                        entries.forEach { emit(formatLongEntry(it)) }
                    } else if (entries.isNotEmpty()) {
                        emit(entries.joinToString("  ") { if (it.isDirectory) "${it.name}/" else it.name })
                    }
                }
            }

            "mkdir" -> {
                val paths = args.filter { !it.startsWith("-") }
                if (paths.isEmpty()) fail("usage: mkdir [-p] <dir>")
                paths.forEach { p ->
                    val dir = ShellPathUtils.normalizeAndResolve(homeDir, cwd, p)
                    if (!dir.exists() && !dir.mkdirs()) {
                        fail("mkdir: cannot create directory '$p'")
                    }
                }
            }

            "touch" -> {
                if (args.isEmpty()) fail("usage: touch <file>")
                args.forEach { p ->
                    val file = ShellPathUtils.normalizeAndResolve(homeDir, cwd, p)
                    file.parentFile?.mkdirs()
                    if (!file.exists()) file.createNewFile()
                    file.setLastModified(System.currentTimeMillis())
                }
            }

            "cat" -> {
                if (args.isEmpty()) {
                    if (stdin.isNotEmpty()) stdin.lines().forEach { emit(it) }
                    else fail("usage: cat <file>")
                } else {
                    args.forEach { p ->
                        val f = ShellPathUtils.normalizeAndResolve(homeDir, cwd, p)
                        when {
                            !f.exists() -> fail("cat: $p: No such file or directory")
                            f.isDirectory -> fail("cat: $p: Is a directory")
                            else -> f.readLines().forEach { emit(it) }
                        }
                    }
                }
            }

            "head", "tail" -> {
                val nIdx = args.indexOf("-n")
                val count = if (nIdx >= 0 && nIdx + 1 < args.size) args[nIdx + 1].toIntOrNull() ?: 10 else 10
                val fileArg = args.filterIndexed { idx, s -> s != "-n" && (nIdx < 0 || idx != nIdx + 1) }.firstOrNull()
                val sourceLines = readInputLines(fileArg, stdin, cwd)
                if (sourceLines == null) {
                    fail("$cmd: cannot read '$fileArg'")
                } else {
                    val picked = if (cmd == "head") sourceLines.take(count) else sourceLines.takeLast(count)
                    picked.forEach { emit(it) }
                }
            }

            "rm" -> {
                val flags = args.filter { it.startsWith("-") }.joinToString("")
                val recursive = 'r' in flags || 'R' in flags
                val force = 'f' in flags
                val paths = args.filter { !it.startsWith("-") }
                if (paths.isEmpty()) fail("usage: rm [-rf] <path>")
                paths.forEach { p ->
                    val target = ShellPathUtils.normalizeAndResolve(homeDir, cwd, p)
                    if (target.canonicalPath == homeDir.canonicalPath) {
                        fail("rm: refusing to remove sandbox HOME")
                    } else if (!target.exists()) {
                        if (!force) fail("rm: cannot remove '$p': No such file or directory")
                    } else if (target.isDirectory && !recursive) {
                        fail("rm: cannot remove '$p': Is a directory (use -r)")
                    } else {
                        target.deleteRecursively()
                    }
                }
            }

            "cp" -> {
                val paths = args.filter { !it.startsWith("-") }
                if (paths.size < 2) {
                    fail("usage: cp <src> <dst>")
                } else {
                    val src = ShellPathUtils.normalizeAndResolve(homeDir, cwd, paths[0])
                    var dst = ShellPathUtils.normalizeAndResolve(homeDir, cwd, paths[1])
                    if (!src.exists()) {
                        fail("cp: '${paths[0]}': No such file or directory")
                    } else {
                        if (dst.isDirectory) dst = File(dst, src.name)
                        dst.parentFile?.mkdirs()
                        if (src.isDirectory) src.copyRecursively(dst, overwrite = true)
                        else src.copyTo(dst, overwrite = true)
                    }
                }
            }

            "mv" -> {
                val paths = args.filter { !it.startsWith("-") }
                if (paths.size < 2) {
                    fail("usage: mv <src> <dst>")
                } else {
                    val src = ShellPathUtils.normalizeAndResolve(homeDir, cwd, paths[0])
                    var dst = ShellPathUtils.normalizeAndResolve(homeDir, cwd, paths[1])
                    if (!src.exists()) {
                        fail("mv: '${paths[0]}': No such file or directory")
                    } else {
                        if (dst.isDirectory) dst = File(dst, src.name)
                        dst.parentFile?.mkdirs()
                        if (!src.renameTo(dst)) {
                            src.copyRecursively(dst, overwrite = true)
                            src.deleteRecursively()
                        }
                    }
                }
            }

            "grep" -> {
                val flags = args.filter { it.startsWith("-") }.joinToString("")
                val ignoreCase = 'i' in flags
                val lineNumbers = 'n' in flags
                val nonFlags = args.filter { !it.startsWith("-") }
                if (nonFlags.isEmpty()) {
                    fail("usage: grep [-in] <pattern> [file]")
                } else {
                    val pattern = nonFlags[0]
                    val fileArg = nonFlags.getOrNull(1)
                    val inputLines = readInputLines(fileArg, stdin, cwd)
                    if (inputLines == null) {
                        fail("grep: $fileArg: No such file or directory")
                    } else {
                        val regex = try {
                            if (ignoreCase) Regex(pattern, RegexOption.IGNORE_CASE) else Regex(pattern)
                        } catch (_: Exception) {
                            Regex(Regex.escape(pattern), if (ignoreCase) setOf(RegexOption.IGNORE_CASE) else emptySet())
                        }
                        val matches = inputLines.mapIndexedNotNull { idx, line ->
                            if (regex.containsMatchIn(line)) {
                                if (lineNumbers) "${idx + 1}:$line" else line
                            } else null
                        }
                        matches.forEach { emit(it) }
                        if (matches.isEmpty()) exitCode = 1
                    }
                }
            }

            "wc" -> {
                val fileArg = args.firstOrNull { !it.startsWith("-") }
                val inputLines = readInputLines(fileArg, stdin, cwd)
                if (inputLines == null) {
                    fail("wc: $fileArg: No such file or directory")
                } else {
                    val text = inputLines.joinToString("\n")
                    val lc = if (text.isEmpty()) 0 else inputLines.size
                    val wc = if (text.isBlank()) 0 else text.trim().split(Regex("\\s+")).size
                    val bc = text.toByteArray(Charsets.UTF_8).size
                    val suffix = if (fileArg != null) " $fileArg" else ""
                    emit("  $lc   $wc   $bc$suffix")
                }
            }

            "sort" -> {
                val rev = args.contains("-r")
                val fileArg = args.firstOrNull { !it.startsWith("-") }
                val inputLines = readInputLines(fileArg, stdin, cwd) ?: emptyList()
                val sorted = if (rev) inputLines.sortedDescending() else inputLines.sorted()
                sorted.forEach { emit(it) }
            }

            "uniq" -> {
                val fileArg = args.firstOrNull { !it.startsWith("-") }
                val inputLines = readInputLines(fileArg, stdin, cwd) ?: emptyList()
                var prev: String? = null
                for (l in inputLines) {
                    if (l != prev) emit(l)
                    prev = l
                }
            }

            "rev" -> {
                val inputLines = if (stdin.isNotEmpty()) stdin.lines() else args
                inputLines.forEach { emit(it.reversed()) }
            }

            "tr" -> {
                if (args.size < 2) {
                    fail("usage: tr <from> <to>")
                } else {
                    val from = args[0]
                    val to = args[1]
                    stdin.lines().forEach { line ->
                        var out = line
                        for (i in from.indices) {
                            val targetChar = to.getOrNull(i) ?: to.lastOrNull() ?: continue
                            out = out.replace(from[i], targetChar)
                        }
                        emit(out)
                    }
                }
            }

            "tee" -> {
                val fileArg = args.firstOrNull()
                if (fileArg != null) {
                    val f = ShellPathUtils.normalizeAndResolve(homeDir, cwd, fileArg)
                    f.parentFile?.mkdirs()
                    f.writeText(if (stdin.isEmpty()) "" else "$stdin\n")
                }
                if (stdin.isNotEmpty()) stdin.lines().forEach { emit(it) }
            }

            "find" -> {
                val pathArg = args.firstOrNull { !it.startsWith("-") } ?: "."
                val startDir = ShellPathUtils.normalizeAndResolve(homeDir, cwd, pathArg)
                if (!startDir.exists()) {
                    fail("find: '$pathArg': No such file or directory")
                } else {
                    startDir.walkTopDown().forEach { f ->
                        if (f.name == ".termai_initialized") return@forEach
                        val rel = ShellPathUtils.displayPath(homeDir, f.canonicalPath)
                        emit(rel)
                    }
                }
            }

            "tree" -> {
                val pathArg = args.firstOrNull { !it.startsWith("-") } ?: "."
                val root = ShellPathUtils.normalizeAndResolve(homeDir, cwd, pathArg)
                if (!root.exists()) {
                    fail("tree: '$pathArg': No such file or directory")
                } else {
                    emit(ShellPathUtils.displayPath(homeDir, root.canonicalPath), LineKind.INFO)
                    printTree(root, "", ::emit)
                }
            }

            "stat" -> {
                val p = args.firstOrNull()
                if (p == null) {
                    fail("usage: stat <file>")
                } else {
                    val f = ShellPathUtils.normalizeAndResolve(homeDir, cwd, p)
                    if (!f.exists()) fail("stat: cannot stat '$p': No such file or directory")
                    else {
                        emit("  File: ${f.name}")
                        emit("  Type: ${if (f.isDirectory) "directory" else "regular file"}")
                        emit("  Size: ${f.length()} bytes (${ShellPathUtils.formatSize(f.length())})")
                        emit("Modify: ${ShellPathUtils.formatDate(f.lastModified())}")
                    }
                }
            }

            "edit", "nano" -> {
                val p = args.firstOrNull()
                if (p == null) {
                    fail("usage: $cmd <file>")
                } else {
                    val f = ShellPathUtils.normalizeAndResolve(homeDir, cwd, p)
                    if (f.isDirectory) fail("$cmd: '$p' is a directory")
                    else {
                        f.parentFile?.mkdirs()
                        if (!f.exists()) f.createNewFile()
                        effects += ShellSideEffect.OpenEditor(f)
                        emit("Opening ${f.name} in editor…", LineKind.INFO)
                    }
                }
            }

            "sh" -> {
                val p = args.firstOrNull()
                if (p == null) {
                    fail("usage: sh <script.sh>")
                } else {
                    val f = ShellPathUtils.normalizeAndResolve(homeDir, cwd, p)
                    if (!f.exists() || f.isDirectory) {
                        fail("sh: $p: No such script file")
                    } else {
                        var scwd = cwd
                        var senv = env
                        var saliases = aliases
                        for (scriptLine in f.readLines()) {
                            val clean = scriptLine.trim()
                            if (clean.isEmpty() || clean.startsWith("#")) continue
                            val sub = execute(clean, scwd, senv, saliases, installedPackages, history)
                            lines += sub.lines
                            effects += sub.sideEffects
                            scwd = sub.newCwd
                            senv = sub.newEnv
                            saliases = sub.newAliases
                            exitCode = sub.exitCode
                        }
                        newCwd = scwd
                        newEnv = senv
                        newAliases = saliases
                    }
                }
            }

            "json" -> {
                val fileArg = args.firstOrNull()
                val raw = if (fileArg != null) {
                    val f = ShellPathUtils.normalizeAndResolve(homeDir, cwd, fileArg)
                    if (!f.exists()) {
                        fail("json: $fileArg: No such file or directory")
                        return ShellExecutionResult(lines, newCwd, newEnv, newAliases, exitCode, errMsg, effects)
                    }
                    f.readText()
                } else stdin
                try {
                    val trimmedJson = raw.trim()
                    val formatted = if (trimmedJson.startsWith("[")) {
                        JSONArray(trimmedJson).toString(2)
                    } else {
                        JSONObject(trimmedJson).toString(2)
                    }
                    formatted.lines().forEach { emit(it) }
                } catch (e: Exception) {
                    fail("json: invalid JSON (${e.message})")
                }
            }

            "base64" -> {
                val decode = args.contains("-d")
                val input = if (stdin.isNotEmpty()) stdin else args.filter { it != "-d" }.joinToString(" ")
                if (input.isEmpty()) fail("usage: echo text | base64 [-d]")
                else emit(if (decode) ShellPathUtils.decodeBase64(input) else ShellPathUtils.encodeBase64(input))
            }

            "sha256sum", "md5sum" -> {
                val algo = if (cmd == "sha256sum") "SHA-256" else "MD5"
                val fileArg = args.firstOrNull()
                if (fileArg != null) {
                    val f = ShellPathUtils.normalizeAndResolve(homeDir, cwd, fileArg)
                    if (!f.exists() || f.isDirectory) fail("$cmd: $fileArg: No such file")
                    else emit("${ShellPathUtils.hashBytes(f.readBytes(), algo)}  ${f.name}")
                } else {
                    emit("${ShellPathUtils.hashBytes(stdin.toByteArray(), algo)}  -")
                }
            }

            "calc", "expr" -> {
                val expression = args.joinToString(" ")
                if (expression.isBlank()) fail("usage: $cmd <expression>")
                else {
                    try {
                        val value = ArithmeticEvaluator.evaluate(expression)
                        if (value % 1.0 == 0.0) emit(value.toLong().toString())
                        else emit(value.toString())
                    } catch (e: Exception) {
                        fail("$cmd: ${e.message}")
                    }
                }
            }

            "seq" -> {
                val start = if (args.size >= 2) args[0].toIntOrNull() ?: 1 else 1
                val end = when {
                    args.size >= 2 -> args[1].toIntOrNull() ?: 10
                    args.size == 1 -> args[0].toIntOrNull() ?: 10
                    else -> 10
                }
                val step = if (start <= end) 1 else -1
                var n = start
                var count = 0
                while (if (step > 0) n <= end else n >= end) {
                    emit(n.toString())
                    n += step
                    count++
                    if (count >= 200) break
                }
            }

            "df" -> {
                val t = deviceInfoProvider()
                emit("Filesystem        Total    Free     Mounted on", LineKind.INFO)
                val totalStr = if (t.totalBytes > 0) ShellPathUtils.formatSize(t.totalBytes) else "N/A"
                val freeStr = if (t.freeBytes > 0) ShellPathUtils.formatSize(t.freeBytes) else "N/A"
                emit("termai-sandbox    ${totalStr.padEnd(8)} ${freeStr.padEnd(8)} ~")
            }

            "ps" -> {
                emit("  PID TTY      CMD", LineKind.INFO)
                emit("    1 pts/0    termai-sh")
                emit("   42 pts/0    ai-copilot (sample)")
            }

            "neofetch" -> {
                val t = deviceInfoProvider()
                val free = if (t.freeBytes > 0) ShellPathUtils.formatSize(t.freeBytes) else "sandbox"
                val art = listOf(
                    "   _____ ___      OS: Android ${t.androidRelease} (API ${t.sdkInt})",
                    "  |_   _|_ _|     Host: ${t.manufacturer} ${t.model}",
                    "    | |  | |      Arch: ${t.abi}",
                    "    | |  | |      Shell: termai-sh 1.0",
                    "    |_| |___|     Storage Free: $free",
                    "   > _  ✦ AI      Packages: ${installedPackages.size} modules"
                )
                art.forEach { emit(it, LineKind.SUCCESS) }
            }

            "pkg", "apt" -> {
                val sub = args.firstOrNull() ?: "help"
                val arg = args.getOrNull(1)
                when (sub) {
                    "list-installed", "list" -> {
                        emit("Installed sandbox utility modules:", LineKind.INFO)
                        WorkspaceInitializer.catalog.filter { it.name in installedPackages }.forEach {
                            emit("  ${it.name} (${it.version}) — ${it.description}")
                        }
                    }
                    "search" -> {
                        val query = arg?.lowercase().orEmpty()
                        val matches = WorkspaceInitializer.catalog.filter {
                            query.isEmpty() || query in it.name || query in it.description.lowercase()
                        }
                        matches.forEach {
                            val badge = if (it.name in installedPackages) "[installed]" else "[available]"
                            emit("  ${it.name} ${it.version} $badge — ${it.description}")
                        }
                    }
                    "install" -> {
                        val pkg = WorkspaceInitializer.catalog.firstOrNull { it.name == arg }
                        if (pkg == null) fail("pkg: package '$arg' not found (try: pkg search)")
                        else {
                            effects += ShellSideEffect.UpdatePackages(installedPackages + pkg.name)
                            emit("Enabling sandbox module '${pkg.name}' (${pkg.version})…", LineKind.INFO)
                            emit("Done. Note: modules are built-in sandbox utilities.", LineKind.SUCCESS)
                        }
                    }
                    "remove", "uninstall" -> {
                        if (arg == null || arg !in installedPackages) fail("pkg: '$arg' is not installed")
                        else if (arg == "coreutils" || arg == "termai-cli") fail("pkg: cannot remove essential module '$arg'")
                        else {
                            effects += ShellSideEffect.UpdatePackages(installedPackages - arg)
                            emit("Removed module '$arg' from active profile.", LineKind.SUCCESS)
                        }
                    }
                    else -> {
                        emit("Usage: pkg [list-installed | search <q> | install <name> | remove <name>]", LineKind.INFO)
                    }
                }
            }

            "ai" -> {
                val prompt = args.joinToString(" ")
                if (prompt.isBlank()) fail("usage: ai <question or command request>")
                else effects += ShellSideEffect.AskAi(prompt)
            }

            "explain" -> {
                val target = args.joinToString(" ")
                if (target.isBlank()) fail("usage: explain <command>")
                else effects += ShellSideEffect.ExplainCommand(target)
            }

            "fix" -> effects += ShellSideEffect.FixLastError

            "gen" -> {
                val task = args.joinToString(" ")
                if (task.isBlank()) fail("usage: gen <script task>")
                else effects += ShellSideEffect.GenerateScript(task)
            }

            "man" -> {
                val target = args.firstOrNull()
                if (target == null) fail("usage: man <command>")
                else emit(manualFor(target), LineKind.INFO)
            }

            "help" -> {
                emit("TermAI Built-in Shell Commands (sandboxed workspace):", LineKind.INFO)
                emit("  Files:   ls [-la], cd, pwd, mkdir, touch, cat, head, tail, rm [-rf], cp, mv, find, tree, stat, edit/nano")
                emit("  Text:    echo, grep [-in], wc, sort, uniq, rev, tr, tee, json")
                emit("  System:  whoami, hostname, uname [-a], date, env, export, unset, alias, which, history, df, ps, neofetch")
                emit("  Utils:   calc, expr, seq, base64 [-d], sha256sum, md5sum, sh <script>, pkg, clear")
                emit("  AI:      ai <prompt>, explain <cmd>, fix, gen <task>", LineKind.AI_HEADER)
                emit("  Shell:   Supports pipes (|), redirects (>, >>), &&, ;, \$VAR, ~, TAB complete", LineKind.INFO)
            }

            else -> {
                fail("termai-sh: $cmd: command not found (try 'help' or 'ai how to $cmd')", 127)
            }
        }

        return ShellExecutionResult(lines, newCwd, newEnv, newAliases, exitCode, errMsg, effects)
    }

    private fun readInputLines(fileArg: String?, stdin: String, cwd: String): List<String>? {
        return if (fileArg != null) {
            val f = ShellPathUtils.normalizeAndResolve(homeDir, cwd, fileArg)
            if (!f.exists() || f.isDirectory) null else f.readLines()
        } else {
            if (stdin.isEmpty()) emptyList() else stdin.lines()
        }
    }

    private fun formatLongEntry(file: File): String {
        val perms = if (file.isDirectory) "drwxr-xr-x" else if (file.name.endsWith(".sh")) "-rwxr-xr-x" else "-rw-r--r--"
        val size = ShellPathUtils.formatSize(if (file.isDirectory) 0L else file.length()).padStart(6)
        val date = ShellPathUtils.formatDate(file.lastModified())
        val name = if (file.isDirectory) "${file.name}/" else file.name
        return "$perms  $size  $date  $name"
    }

    private fun printTree(dir: File, prefix: String, emit: (String) -> Unit) {
        val children = dir.listFiles()
            ?.filter { it.name != ".termai_initialized" }
            ?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
            .orEmpty()
        children.forEachIndexed { idx, file ->
            val isLast = idx == children.lastIndex
            val connector = if (isLast) "└── " else "├── "
            emit("$prefix$connector${file.name}${if (file.isDirectory) "/" else ""}")
            if (file.isDirectory) {
                printTree(file, prefix + if (isLast) "    " else "│   ", emit)
            }
        }
    }

    private fun manualFor(cmd: String): String = when (cmd) {
        "ls" -> "ls [-la] [path] — List directory contents inside the TermAI sandbox."
        "grep" -> "grep [-in] <pattern> [file] — Print lines matching regex pattern. Works with pipes."
        "ai" -> "ai <prompt> — Ask the AI assistant inline inside the terminal stream."
        "explain" -> "explain <command> — Explain a shell command and its flags."
        "fix" -> "fix — Inspect the last failed command and suggest a fix."
        "gen" -> "gen <task> — Generate a starter script template."
        "pkg" -> "pkg [list-installed|search|install|remove] — Manage sandbox utility modules."
        "edit", "nano" -> "edit <file> — Open a workspace file in the built-in monospace code editor."
        "sh" -> "sh <file.sh> — Execute shell commands inside a script line by line."
        else -> "$cmd — Built-in TermAI command. Run 'help' for the full command list."
    }

    private data class RedirectSpec(val command: String, val targetFile: String?, val append: Boolean)

    private fun splitRedirection(statement: String): RedirectSpec {
        var inSingle = false
        var inDouble = false
        for (i in statement.indices) {
            val c = statement[i]
            if (c == '\'' && !inDouble) inSingle = !inSingle
            else if (c == '"' && !inSingle) inDouble = !inDouble
            else if (c == '>' && !inSingle && !inDouble) {
                val append = i + 1 < statement.length && statement[i + 1] == '>'
                val cmd = statement.substring(0, i).trim()
                val target = statement.substring(i + if (append) 2 else 1).trim().trim('"', '\'')
                return RedirectSpec(cmd, target.ifEmpty { null }, append)
            }
        }
        return RedirectSpec(statement, null, false)
    }

    private fun splitTopLevel(input: String): List<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()
        val current = StringBuilder()
        var inSingle = false
        var inDouble = false
        var pendingOp = ""
        var i = 0
        while (i < input.length) {
            val c = input[i]
            if (c == '\'' && !inDouble) inSingle = !inSingle
            else if (c == '"' && !inSingle) inDouble = !inDouble
            else if (!inSingle && !inDouble) {
                if (c == ';') {
                    result += pendingOp to current.toString()
                    current.clear()
                    pendingOp = ";"
                    i++
                    continue
                }
                if (c == '&' && i + 1 < input.length && input[i + 1] == '&') {
                    result += pendingOp to current.toString()
                    current.clear()
                    pendingOp = "&&"
                    i += 2
                    continue
                }
            }
            current.append(c)
            i++
        }
        if (current.isNotBlank()) result += pendingOp to current.toString()
        return result
    }

    private fun splitByCharOutsideQuotes(input: String, delimiter: Char): List<String> {
        val parts = mutableListOf<String>()
        val sb = StringBuilder()
        var inSingle = false
        var inDouble = false
        for (c in input) {
            if (c == '\'' && !inDouble) inSingle = !inSingle
            else if (c == '"' && !inSingle) inDouble = !inDouble
            else if (c == delimiter && !inSingle && !inDouble) {
                parts += sb.toString()
                sb.clear()
                continue
            }
            sb.append(c)
        }
        parts += sb.toString()
        return parts
    }

    private fun tokenize(input: String, env: Map<String, String>): List<String> {
        val tokens = mutableListOf<String>()
        val current = StringBuilder()
        var inSingle = false
        var inDouble = false
        var i = 0
        while (i < input.length) {
            val c = input[i]
            when {
                c == '\'' && !inDouble -> inSingle = !inSingle
                c == '"' && !inSingle -> inDouble = !inDouble
                c == '$' && !inSingle -> {
                    val start = i + 1
                    var end = start
                    while (end < input.length && (input[end].isLetterOrDigit() || input[end] == '_')) end++
                    if (end > start) {
                        val key = input.substring(start, end)
                        current.append(env[key].orEmpty())
                        i = end
                        continue
                    } else {
                        current.append(c)
                    }
                }
                c.isWhitespace() && !inSingle && !inDouble -> {
                    if (current.isNotEmpty()) {
                        tokens += current.toString()
                        current.clear()
                    }
                }
                else -> current.append(c)
            }
            i++
        }
        if (current.isNotEmpty()) tokens += current.toString()
        return tokens
    }
}
