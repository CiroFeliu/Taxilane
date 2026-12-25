package dev.taxilane.infrastructure

import dev.taxilane.BuildInfo
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.model.HotMcpLaunchFailure
import dev.taxilane.domain.model.HotMcpLaunchProblem
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class GradleHotMcpLaunchReaderTest {

    private val folder: Path = Files.createTempDirectory("hot-mcp-reader")
    private val scripts = folder.resolve("scripts")
    private val output = folder.resolve("worktree/build/taxilane/hot-mcp/desktopApp/launch.json")

    @AfterTest
    fun cleanUp() {
        folder.toFile().deleteRecursively()
    }

    @Test
    fun `runs the module's launch task from the worktree with the init script and without the configuration cache`() = runTest {
        val executor = FakeShellCommandExecutor()

        GradleHotMcpLaunchReader(executor, scripts.toString()).read("/w", ":desktopApp", output.toString())

        val script = scripts.resolve(GradleHotMcpLaunchReader.INIT_SCRIPT_NAME)
        assertEquals(
            listOf(
                Path.of("/w", "gradlew").toString(), "-q", "--console=plain", "--no-configuration-cache", "-I", script.toString(),
                "-Ptaxilane.hotmcp.module=:desktopApp", "-Ptaxilane.hotmcp.output=$output", ":desktopApp:taxilaneHotMcpLaunch",
            ),
            executor.executedCommands.single(),
        )
        assertEquals(listOf<String?>("/w"), executor.workingDirectories)
        assertEquals(GradleHotMcpLaunchReader.INIT_SCRIPT, script.readText())
        assertTrue(Files.isDirectory(output.parent))
    }

    @Test
    fun `an old launch is removed before reading and an outdated script is rewritten`() = runTest {
        Files.createDirectories(output.parent)
        output.writeText("old")
        Files.createDirectories(scripts)
        scripts.resolve(GradleHotMcpLaunchReader.INIT_SCRIPT_NAME).writeText("old script")

        GradleHotMcpLaunchReader(FakeShellCommandExecutor(), scripts.toString()).read("/w", ":desktopApp", output.toString())

        assertFalse(Files.exists(output))
        assertEquals(GradleHotMcpLaunchReader.INIT_SCRIPT, scripts.resolve(GradleHotMcpLaunchReader.INIT_SCRIPT_NAME).readText())
    }

    @Test
    fun `a Gradle failure names what went wrong`() = runTest {
        val stderr = "\nFAILURE: Build failed with an exception.\n\n* What went wrong:\n" +
            "Execution failed for task ':desktopApp:taxilaneHotMcpLaunch'.\n> :desktopApp has no Hot Reload MCP task (hotMcpServer)\n"
        val executor = FakeShellCommandExecutor { FakeShellCommandExecutor.failure(it, stderr = stderr) }

        val error = runCatching { GradleHotMcpLaunchReader(executor, scripts.toString()).read("/w", ":desktopApp", output.toString()) }.exceptionOrNull()

        assertEquals(
            HotMcpLaunchProblem.GradleFailed(":desktopApp", ":desktopApp has no Hot Reload MCP task (hotMcpServer)"),
            assertIs<HotMcpLaunchFailure>(error).problem,
        )
    }

    @Test
    fun `the failure detail falls back to the first line and then to the exit code`() {
        assertEquals("Task 'taxilaneHotMcpLaunch' not found", GradleHotMcpLaunchReader.failureDetail("\nTask 'taxilaneHotMcpLaunch' not found\n", 1))
        assertEquals("exit code 127", GradleHotMcpLaunchReader.failureDetail("  \n", 127))
    }

    @Test
    fun `the init script reads the server task without running it`() {
        val script = GradleHotMcpLaunchReader.INIT_SCRIPT
        assertTrue(script.contains("tasks.register(\"taxilaneHotMcpLaunch\")"))
        assertTrue(script.contains("getPidFilePath"))
        assertTrue(script.contains("outputs.files"))
        assertFalse(script.contains("dependsOn"))
    }

    @Test
    fun `an up to date script is left as it is`() = runTest {
        val reader = GradleHotMcpLaunchReader(FakeShellCommandExecutor(), scripts.toString())
        reader.read("/w", ":desktopApp", output.toString())
        val script = scripts.resolve(GradleHotMcpLaunchReader.INIT_SCRIPT_NAME)
        val writtenAt = Files.getLastModifiedTime(script)

        reader.read("/w", ":desktopApp", output.toString())

        assertEquals(writtenAt, Files.getLastModifiedTime(script))
    }

    @Test
    fun `without a reader on this host reading fails as a Gradle failure`() = runTest {
        val error = runCatching { dev.taxilane.domain.io.HotMcpLaunchReader.NONE.read("/w", ":desktopApp", output.toString()) }.exceptionOrNull()

        assertIs<HotMcpLaunchProblem.GradleFailed>(assertIs<HotMcpLaunchFailure>(error).problem)
        assertEquals("", dev.taxilane.domain.io.HotMcpLaunchReader.NONE.fingerprint)
    }

    @Test
    fun `the fingerprint changes with the version and with the init script`() {
        val current = GradleHotMcpLaunchReader.fingerprintOf("1.4.1", "script")

        assertEquals(current, GradleHotMcpLaunchReader.fingerprintOf("1.4.1", "script"))
        assertNotEquals(current, GradleHotMcpLaunchReader.fingerprintOf("1.5.0", "script"))
        assertNotEquals(current, GradleHotMcpLaunchReader.fingerprintOf("1.4.1", "another script"))
        assertEquals(
            GradleHotMcpLaunchReader.fingerprintOf(BuildInfo.VERSION, GradleHotMcpLaunchReader.INIT_SCRIPT),
            GradleHotMcpLaunchReader(FakeShellCommandExecutor(), scripts.toString()).fingerprint,
        )
    }

    @Test
    fun `the init script lists the folders of buildSrc and every build of the composite`() {
        val script = GradleHotMcpLaunchReader.INIT_SCRIPT

        assertTrue(script.contains("root.resolve(\"buildSrc\")"))
        assertTrue(script.contains("gradle.includedBuilds.map { it.projectDir }"))
        assertTrue(script.contains("gradle.settingsEvaluated { hotMcpBuildFolders.add(rootDir.absolutePath) }"))
        assertTrue(script.contains("\"buildLogicFolders\" to"))
    }
}
