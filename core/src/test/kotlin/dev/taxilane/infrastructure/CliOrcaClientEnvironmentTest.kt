package dev.taxilane.infrastructure

import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.model.AgentLaunchLine
import dev.taxilane.domain.model.EnvironmentCommand
import dev.taxilane.domain.model.OrcaWorkspace
import dev.taxilane.domain.model.WorktreeError
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CliOrcaClientEnvironmentTest {

    private val orca = "/opt/homebrew/bin/orca"
    private val worktree = "/projects/worktrees/TASK-1"
    private val variables = listOf("API_TOKEN" to "made-up-token-value-1234", "QUOTED" to "it's \"made-up\"")
    private val lines = listOf(false, true).map { EnvironmentCommand.launchLine(variables, "claude -n main-repo-task-1", it) }

    private fun quoted(text: String): String = JsonPrimitive(text).toString()

    private fun shownCommand(line: AgentLaunchLine) =
        listOf(orca, "terminal", "create", "--worktree", "path:$worktree", "--title", "main-repo-task-1", "--command", line.shown, "--focus", "--json")

    private suspend fun failure(line: AgentLaunchLine, respond: (List<String>) -> CommandResult): WorktreeError.OrcaCommandFailed {
        val executor = FakeShellCommandExecutor(respond)
        val client = CliOrcaClient(executor, findExecutable = { orca }, osName = "Mac OS X")
        val error = assertFailsWith<WorktreeError.OrcaCommandFailed> {
            client.createTerminal(OrcaWorkspace.Worktree(worktree), "main-repo-task-1", line, focus = true)
        }
        assertEquals(line.text, executor.executedCommands.single()[8])
        assertEquals(shownCommand(line), error.command)
        assertFalse("made-up" in error.command.toString() + error.detail + error.message, error.detail)
        return error
    }

    @Test
    fun `a terminal that times out shows the command without the values`() = runTest {
        lines.forEach { line ->
            val error = failure(line) { throw CommandExecutionException.TimedOut(it, CommandTimeouts.LOCAL_TOOL) }

            assertEquals("The command did not finish within 1m: " + shownCommand(line).joinToString(" "), error.detail)
        }
    }

    @Test
    fun `Orca's error message has the values removed`() = runTest {
        lines.forEach { line ->
            val error = failure(line) { CommandResult(it, 1, """{"ok":false,"error":{"message":${quoted("can't run ${it[8]}")}}}""", "") }

            assertTrue(error.detail.startsWith("can't run ") && "<hidden>" in error.detail && "API_TOKEN" in error.detail, error.detail)
        }
    }

    @Test
    fun `Orca's standard error has the values removed, also when it repeats them inside JSON`() = runTest {
        lines.forEach { line ->
            val plain = failure(line) { CommandResult(it, 2, "", "error: invalid value '${it[8]}'\n") }
            val nested = failure(line) { CommandResult(it, 2, "", """{"error":42,"given":${quoted(it[8])}}""") }

            assertTrue(plain.detail.startsWith("error: invalid value '") && "<hidden>" in plain.detail, plain.detail)
            assertTrue(nested.detail.startsWith("""{"error":42,"given":""") && "<hidden>" in nested.detail, nested.detail)
        }
    }

    @Test
    fun `a failure Orca doesn't explain keeps Taxilane's own words`() = runTest {
        val short = EnvironmentCommand.launchLine(listOf("FLAG" to "2", "WORD" to "unexpected"), "claude -n main-repo-task-1", usesPowerShell = false)

        assertEquals("exit code 2", failure(short) { CommandResult(it, 2, "", " ") }.detail)
        assertEquals("unexpected response from Orca", failure(short) { CommandResult(it, 0, """{"ok":true,"result":{}}""", "") }.detail)
    }

    @Test
    fun `a value shorter than four characters stays in Orca's explanation and never in the command`() = runTest {
        val short = EnvironmentCommand.launchLine(listOf("ROOT" to "/", "PORT" to "80"), "claude -n main-repo-task-1", usesPowerShell = false)

        val error = failure(short) { CommandResult(it, 1, "", "can't open /srv/app on port 8080") }

        assertEquals("can't open /srv/app on port 8080", error.detail)
        assertEquals("env 'ROOT=<hidden>' 'PORT=<hidden>' claude -n main-repo-task-1", error.command[8])
    }

    @Test
    fun `a line without environment keeps the command and Orca's explanation`() = runTest {
        val line = AgentLaunchLine.plain("claude -n main-repo-task-1")

        val error = failure(line) { CommandResult(it, 1, "", "no worktree for ${it[8]}") }

        assertEquals("no worktree for claude -n main-repo-task-1", error.detail)
    }
}
