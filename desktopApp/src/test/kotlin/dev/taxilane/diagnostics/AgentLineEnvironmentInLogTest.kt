package dev.taxilane.diagnostics

import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.model.EnvironmentCommand
import dev.taxilane.domain.model.OrcaWorkspace
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.usecase.ClaudeSessionNaming
import dev.taxilane.domain.usecase.DiagnosticReport
import dev.taxilane.domain.usecase.HerdrAppAgentLauncher
import dev.taxilane.domain.usecase.OrcaAgentLauncher
import dev.taxilane.infrastructure.CliHerdrAppClient
import dev.taxilane.infrastructure.CliOrcaClient
import dev.taxilane.infrastructure.RotatingFileDiagnosticsLog
import dev.taxilane.ui.components.ShownErrorLog
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.i18n.describe
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class AgentLineEnvironmentInLogTest {

    private val worktree = "/home/dev/projects/worktrees/TASK-9"
    private val project = Project(
        id = "p",
        name = "main-repo",
        config = ProjectConfig(baseRepositoryPath = "/home/dev/projects/main-repo", worktreesRoot = "/home/dev/projects/worktrees", secretFiles = emptyList()),
    )
    private val values = listOf(
        "API_TOKEN" to "made-up-token-value-1234",
        "DATABASE_URL" to "postgres://app:made-up-password@db.example.test:5432/app",
        "GREETING" to "made-up phrase: with a reason",
        "NOTE" to "because made-up-note-value",
        "JSON" to "{\"key\":\"made-up-json-value\"}",
        "LIST" to "(made-up-bracket-value) made-up-after-bracket",
        "WINDOWS" to "C:\\made-up\\folder",
        "QUOTED" to "'made-up-quoted-value' made-up-after-quote",
    )

    private val logs = Files.createTempDirectory("agent-line-environment-log")

    @AfterTest
    fun removeLogs() {
        logs.toFile().deleteRecursively()
    }

    private class Tool(val flag: String, val errorAnswer: (String) -> String, val emptyAnswer: String, val launched: String, val idle: String)

    private val orcaTool = Tool(
        flag = "--command",
        errorAnswer = { """{"ok":false,"error":{"message":$it}}""" },
        emptyAnswer = """{"ok":true,"result":{}}""",
        launched = """{"ok":true,"result":{"terminal":{"handle":"term_1"}}}""",
        idle = """{"ok":true,"result":{"terminal":{}}}""",
    )
    private val appTool = Tool(
        flag = "--argv",
        errorAnswer = { """{"error":{"message":$it}}""" },
        emptyAnswer = "{}",
        launched = """{"space":"sp1","tab":"tb1","terminal":"t1"}""",
        idle = """{"terminals":[]}""",
    )

    private val failures: Map<String, (Tool, List<String>, String) -> CommandResult> = mapOf(
        "timeout" to { _, command, _ -> throw CommandExecutionException.TimedOut(command, CommandTimeouts.LOCAL_TOOL) },
        "error exit" to { _, command, line -> CommandResult(command, 2, "", "error: invalid value '$line'") },
        "error answer" to { tool, command, line -> CommandResult(command, 1, tool.errorAnswer(quoted(line)), "") },
        "unreadable answer" to { _, command, line -> CommandResult(command, 1, "", """{"error":42,"given":${quoted(line)}}""") },
        "unexpected answer" to { tool, command, _ -> CommandResult(command, 0, tool.emptyAnswer, "") },
        "agent not started" to { tool, command, _ -> CommandResult(command, 0, tool.launched, "") },
    )

    private val openings: Map<String, suspend (FakeShellCommandExecutor, String, Pair<String, String>, Boolean) -> Unit> = mapOf(
        "Orca terminal" to { executor, cwd, variable, powershell ->
            val orca = CliOrcaClient(executor, findExecutable = { "/usr/local/bin/orca" }, osName = "Mac OS X")
            OrcaAgentLauncher(orca, ClaudeSessionNaming(), 10.seconds, takesFocus = true)
                .start(OrcaWorkspace.Worktree(cwd), cwd, "claude", "Claude", "main-repo-task-9") { EnvironmentCommand.launchLine(listOf(variable), it, powershell) }
        },
        "Herdr app space" to { executor, cwd, variable, powershell -> appLauncher(executor, powershell).start(cwd, null, "TASK-9", "claude", "Claude", "main-repo-task-9", listOf(variable)) },
        "Herdr app tab" to { executor, cwd, variable, powershell -> appLauncher(executor, powershell).start(cwd, "sp1", "TASK-9", "claude", "Claude", "main-repo-task-9", listOf(variable)) },
    )

    private fun appLauncher(executor: FakeShellCommandExecutor, powershell: Boolean): HerdrAppAgentLauncher {
        val app = CliHerdrAppClient(executor, findExecutable = { "/usr/local/bin/$it" }, home = "/home/dev", variable = { null }, osName = "Mac OS X")
        return HerdrAppAgentLauncher(app, ClaudeSessionNaming(), powershell, 10.seconds, takesFocus = true, hasGitEntry = { false }, canonical = { it })
    }

    private fun quoted(text: String): String = JsonPrimitive(text).toString()

    private class Shown(val report: String, val details: String)

    private suspend fun shownFor(variable: Pair<String, String>, cwd: String, failure: String, opening: String, powershell: Boolean): Shown {
        val tool = if (opening.startsWith("Orca")) orcaTool else appTool
        val executor = FakeShellCommandExecutor { command ->
            val flag = command.indexOf(tool.flag)
            if (flag < 0) CommandResult(command, 0, tool.idle, "") else failures.getValue(failure)(tool, command, command[flag + 1])
        }
        val directory = Files.createTempDirectory(logs, "run")
        val redactor = diagnosticsRedactor("/home/dev", { listOf(project) }, { listOf("feature/TASK-9") })
        val log = RotatingFileDiagnosticsLog(directory, redact = redactor::redact)
        val error = assertFailsWith<WorktreeError> { openings.getValue(opening)(executor, cwd, variable, powershell) }
        assertTrue(executor.executedCommands.any { command -> command.any { "made-up" in it } }, "the value wasn't passed: ${executor.executedCommands}")
        val description = EnglishStrings.describe(error)
        val details = description.details?.asPlainText().orEmpty()
        ShownErrorLog(log).record(error, description.summary, details)
        return Shown(DiagnosticReport("1.0.0", log, redact = redactor::redact).build().substringAfter("Recent entries"), error.message + "\n" + details)
    }

    @Test
    fun `an opening in Orca or the Herdr app that fails doesn't log the environment's values`() = runTest {
        val problems = failures.keys.flatMap { failure ->
            openings.keys.flatMap { opening ->
                listOf(false, true).flatMap { powershell ->
                    listOf(worktree, "/srv/group").flatMap { cwd ->
                        values.mapNotNull { variable ->
                            val shown = shownFor(variable, cwd, failure, opening, powershell)
                            val text = shown.report + "\n" + shown.details
                            val pieces = Regex("made-up[\\w-]*").findAll(variable.second).map { it.value }.filter { it in text }.toList()
                            val named = variable.first in shown.details && "<hidden>" in shown.details
                            "${variable.first} in $cwd, $opening, powershell $powershell, $failure (leaked $pieces, named $named): $text".takeIf { pieces.isNotEmpty() || !named }
                        }
                    }
                }
            }
        }

        assertTrue(problems.isEmpty(), "${problems.size} problems\n" + problems.take(12).joinToString("\n\n"))
    }
}
