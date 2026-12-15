package dev.taxilane.cli.e2e

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SessionEnvironmentEndToEndTest {

    private val sandbox = Sandbox()
    private val environmentFile = sandbox.root.resolve("claude-env.sh")

    @AfterTest
    fun cleanUp() = sandbox.close()

    @Test
    fun `a session started before its emulator sees the serial once the worktree acquires one, and loses it when its reservations are removed`() {
        if (Sandbox.isWindows) return
        sandbox.write(sandbox.pathFolder, "taxilane", "#!/bin/sh\nexec '${Sandbox.launcher()}' \"\$@\"\n").toFile().setExecutable(true)
        val repository = sandbox.repository("main-repo", mapOf(".taxilane.json" to """{ "providers": { "emulator": {} } }""" + "\n"))
        sandbox.taxilaneSucceeds(repository, "project", "add")
        val worktree = Path.of(sandbox.taxilaneSucceeds(repository, "new", "TASK-3").output.lines().last())
        val input = buildJsonObject { put("cwd", worktree.toString()) }.toString()

        val started = sandbox.run(
            listOf(Sandbox.launcher().toString(), "hook", "session-start"),
            worktree,
            environment = mapOf("CLAUDE_ENV_FILE" to environmentFile.toString()),
            input = input,
        )
        assertEquals(0, started.exitCode, started.describe())
        assertEquals("unset", serialSeenBy(worktree))

        val admin = Path.of(sandbox.git(worktree, "rev-parse", "--absolute-git-dir"))
        Thread.sleep(MODIFICATION_TIME_STEP_MILLIS)
        sandbox.write(admin, "taxilane-env.json", """{ "ports": { "emulator": 5558 } }""")
        assertEquals("emulator-5558", serialSeenBy(worktree))

        Files.delete(admin.resolve("taxilane-env.json"))
        assertEquals("unset", serialSeenBy(worktree))
    }

    private fun serialSeenBy(worktree: Path): String {
        val command = sandbox.run(listOf("sh", "-c", ". '$environmentFile'; printf %s \"\${ANDROID_SERIAL-unset}\""), worktree)
        assertEquals(0, command.exitCode, command.describe())
        return command.stdout
    }

    private companion object {
        const val MODIFICATION_TIME_STEP_MILLIS = 1100L
    }
}
