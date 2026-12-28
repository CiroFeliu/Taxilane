package dev.taxilane.infrastructure

import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.model.AgentLaunchLine
import dev.taxilane.domain.model.EnvironmentCommand
import dev.taxilane.domain.model.HerdrAppError
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CliHerdrAppClientEnvironmentTest {

    private val app = "/opt/homebrew/bin/herdr-app"
    private val worktree = "/home/user/projects/worktrees/TASK-123"
    private val shell = listOf("/bin/sh", "-c")
    private val variables = listOf("API_TOKEN" to "made-up-token-value-1234", "QUOTED" to "it's \"made-up\" C:\\made-up")
    private val lines = listOf(false, true).map { EnvironmentCommand.launchLine(variables, "claude -n TASK-123", it) }
    private val launches: Map<String, suspend (CliHerdrAppClient, AgentLaunchLine) -> Unit> = mapOf(
        "space.new" to { client, line -> client.newSpace("TASK-123", worktree, shell, line, focus = true) },
        "tab.new" to { client, line -> client.newTab("sp1", worktree, shell, line, focus = true) },
    )

    private fun quoted(text: String): String = JsonPrimitive(text).toString()

    private fun argvOf(command: List<String>): String = command[command.indexOf("--argv") + 1]

    private suspend fun failures(line: AgentLaunchLine, respond: (List<String>) -> CommandResult): List<HerdrAppError.CommandFailed> =
        launches.map { (name, launch) ->
            val executor = FakeShellCommandExecutor(respond)
            val client = CliHerdrAppClient(executor, findExecutable = { "/opt/homebrew/bin/$it" }, home = "/home/user", variable = { null }, osName = "Mac OS X")
            val error = assertFailsWith<HerdrAppError.CommandFailed> { launch(client, line) }
            val ran = executor.executedCommands.single()
            assertEquals(listOf(app, "do", name), ran.take(3))
            assertEquals("""["/bin/sh","-c",${quoted(line.text)}]""", argvOf(ran))
            assertEquals(ran.map { if (it == argvOf(ran)) """["/bin/sh","-c",${quoted(line.shown)}]""" else it }, error.command)
            assertFalse("made-up" in error.command.toString() + error.detail + error.message, error.detail)
            error
        }

    @Test
    fun `a launch that times out shows the command without the values`() = runTest {
        lines.forEach { line ->
            failures(line) { throw CommandExecutionException.TimedOut(it, CommandTimeouts.LOCAL_TOOL) }.forEach { error ->
                assertEquals("The command did not finish within 1m: " + error.command.joinToString(" "), error.detail)
                assertTrue("API_TOKEN" in error.detail && "<hidden>" in error.detail, error.detail)
            }
        }
    }

    @Test
    fun `the app's error message has the values removed`() = runTest {
        lines.forEach { line ->
            val asObject = failures(line) { CommandResult(it, 1, """{"error":{"message":${quoted("bad argv ${argvOf(it)}")}}}""", "") }
            val asText = failures(line) { CommandResult(it, 0, """{"error":${quoted("bad argv ${argvOf(it)}")}}""", "") }

            (asObject + asText).forEach { assertTrue(it.detail.startsWith("bad argv [") && "<hidden>" in it.detail, it.detail) }
        }
    }

    @Test
    fun `the app's standard error has the values removed, also when it repeats them inside JSON`() = runTest {
        lines.forEach { line ->
            val plain = failures(line) { CommandResult(it, 2, "", "error: invalid value '${argvOf(it)}'\n") }
            val nested = failures(line) { CommandResult(it, 2, "", """{"error":42,"given":${quoted(argvOf(it))}}""") }

            plain.forEach { assertTrue(it.detail.startsWith("error: invalid value '") && "<hidden>" in it.detail, it.detail) }
            nested.forEach { assertTrue(it.detail.startsWith("""{"error":42,"given":""") && "<hidden>" in it.detail, it.detail) }
        }
    }

    @Test
    fun `a failure the app doesn't explain keeps Taxilane's own words`() = runTest {
        val short = EnvironmentCommand.launchLine(listOf("FLAG" to "4", "WORD" to "unexpected"), "claude -n TASK-123", usesPowerShell = false)

        failures(short) { CommandResult(it, 4, "", " ") }.forEach { assertEquals("exit code 4", it.detail) }
        failures(short) { CommandResult(it, 0, "{}", "") }.forEach { assertEquals("unexpected response from the Herdr app", it.detail) }
    }

    @Test
    fun `a value shorter than four characters stays in the app's explanation and never in the command`() = runTest {
        val short = EnvironmentCommand.launchLine(listOf("ROOT" to "/", "PORT" to "80"), "claude -n TASK-123", usesPowerShell = false)

        failures(short) { CommandResult(it, 1, "", "can't open /srv/app on port 8080") }.forEach { error ->
            assertEquals("can't open /srv/app on port 8080", error.detail)
            assertTrue("env 'ROOT=<hidden>' 'PORT=<hidden>' claude -n TASK-123" in argvOf(error.command), error.command.toString())
        }
    }

    @Test
    fun `a line without environment keeps the command and the app's explanation`() = runTest {
        val line = AgentLaunchLine.plain("claude -n TASK-123")

        failures(line) { CommandResult(it, 1, "", "no window for claude -n TASK-123") }.forEach { assertEquals("no window for claude -n TASK-123", it.detail) }
    }
}
