package com.example

import com.example.terminal.ArithmeticEvaluator
import com.example.terminal.ShellExecutor
import com.example.terminal.ShellPathUtils
import com.example.terminal.ShellSideEffect
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import kotlin.io.path.createTempDirectory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ExampleUnitTest {

    private lateinit var homeDir: File
    private lateinit var executor: ShellExecutor
    private val counter = AtomicLong(1L)

    @Before
    fun setup() {
        homeDir = createTempDirectory("termai_test_home").toFile()
        executor = ShellExecutor(
            homeDir = homeDir,
            lineIdProvider = { counter.incrementAndGet() },
            deviceInfoProvider = {
                ShellExecutor.DeviceTelemetry("Pixel", "Google", "15", 35, "arm64-v8a", 1024L * 1024L, 2048L * 1024L)
            }
        )
    }

    @After
    fun tearDown() {
        homeDir.deleteRecursively()
    }

    @Test
    fun testEchoRedirectAndPipeGrep() {
        val env = mapOf("USER" to "termai", "HOME" to homeDir.canonicalPath)
        val writeRes = executor.execute(
            "echo \"alpha\\nbeta\" > notes.txt",
            homeDir.canonicalPath, env, emptyMap(), setOf("coreutils"), emptyList()
        )
        assertEquals(0, writeRes.exitCode)
        assertTrue(File(homeDir, "notes.txt").exists())

        val pipeRes = executor.execute(
            "cat notes.txt | grep -i ALPHA",
            homeDir.canonicalPath, env, emptyMap(), setOf("coreutils", "grep"), emptyList()
        )
        assertEquals(0, pipeRes.exitCode)
        assertEquals(1, pipeRes.lines.size)
        assertTrue(pipeRes.lines.first().text.contains("alpha"))
    }

    @Test
    fun testSandboxPreventsEscapingHome() {
        val resolved = ShellPathUtils.normalizeAndResolve(homeDir, homeDir.canonicalPath, "../../etc/passwd")
        assertEquals(homeDir.canonicalPath, resolved.canonicalPath)
    }

    @Test
    fun testEnvExportAndChainedExecution() {
        val res = executor.execute(
            "export GREET=hello && echo \$GREET world",
            homeDir.canonicalPath, emptyMap(), emptyMap(), setOf("coreutils"), emptyList()
        )
        assertEquals(0, res.exitCode)
        assertEquals("hello", res.newEnv["GREET"])
        assertEquals("hello world", res.lines.last().text)
    }

    @Test
    fun testAiCommandEmitsSideEffect() {
        val res = executor.execute(
            "ai find large files",
            homeDir.canonicalPath, emptyMap(), emptyMap(), setOf("termai-cli"), emptyList()
        )
        assertEquals(0, res.exitCode)
        assertTrue(res.sideEffects.any { it is ShellSideEffect.AskAi && it.prompt == "find large files" })
    }

    @Test
    fun testAutocompleteCommandsAndFiles() {
        File(homeDir, "workspace_notes.txt").writeText("hi")
        assertEquals("neofetch", executor.autocomplete("neo", homeDir.canonicalPath))
        assertEquals("cat workspace_notes.txt", executor.autocomplete("cat work", homeDir.canonicalPath))
    }

    @Test
    fun testArithmeticEvaluator() {
        assertEquals(14.0, ArithmeticEvaluator.evaluate("2 + 3 * 4"), 0.0001)
        assertEquals(20.0, ArithmeticEvaluator.evaluate("(2 + 3) * 4"), 0.0001)
    }
}
