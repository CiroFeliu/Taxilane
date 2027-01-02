package dev.taxilane.diagnostics

import dev.taxilane.domain.ScriptedShellCommandExecutor
import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.usecase.DiagnosticReport
import dev.taxilane.infrastructure.CliHerdrClient
import dev.taxilane.infrastructure.RotatingFileDiagnosticsLog
import dev.taxilane.ui.components.ShownErrorLog
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.i18n.describe
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import java.io.IOException
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class HerdrEnvironmentInLogTest {

    private val logs = Files.createTempDirectory("herdr-environment-log")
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

    private val failures: Map<String, (List<String>) -> CommandResult> = mapOf(
        "can't start" to { command -> throw CommandExecutionException(command, IOException("Argument list too long")) },
        "timeout" to { command -> throw CommandExecutionException.TimedOut(command, CommandTimeouts.LOCAL_TOOL) },
        "error exit" to { command -> CommandResult(command, 2, "", "error: invalid value '${command[command.indexOf("--env") + 1]}' for '--env'") },
        "error answer" to { command -> CommandResult(command, 0, """{"error":{"message":${quoted(command[command.indexOf("--env") + 1])}}}""", "") },
        "unexpected answer" to { command -> CommandResult(command, 0, """{"result":{}}""", "") },
    )
    private val commands: Map<String, suspend (CliHerdrClient, String, Pair<String, String>) -> String> = mapOf(
        "pane split" to { herdr, cwd, variable -> herdr.splitPane("w1:p1", cwd, listOf(variable), focus = true) },
        "tab create" to { herdr, cwd, variable -> herdr.createTab("w1", cwd, listOf(variable), focus = true) },
    )

    @AfterTest
    fun deleteLogs() {
        logs.toFile().deleteRecursively()
    }

    private fun quoted(text: String): String = JsonPrimitive(text).toString()

    private suspend fun loggedFor(variable: Pair<String, String>, cwd: String, failure: (List<String>) -> CommandResult, command: String): String {
        val executor = object : ScriptedShellCommandExecutor() {
            override suspend fun respond(command: List<String>, workingDirectory: String?): CommandResult = failure(command)
        }
        val herdr = CliHerdrClient(executor, findExecutable = { "/usr/local/bin/herdr" }, osName = "Mac OS X")
        val directory = Files.createTempDirectory(logs, "log")
        val redactor = diagnosticsRedactor("/home/dev", { listOf(project) }, { listOf("feature/TASK-9") })
        val log = RotatingFileDiagnosticsLog(directory, redact = redactor::redact)
        val error = assertFailsWith<WorktreeError.HerdrCommandFailed> { commands.getValue(command)(herdr, cwd, variable) }
        val description = EnglishStrings.describe(error)
        ShownErrorLog(log).record(error, description.summary, description.details?.asPlainText())
        return DiagnosticReport("1.0.0", log, redact = redactor::redact).build().substringAfter("Recent entries")
    }

    @Test
    fun `a Herdr command that fails doesn't log the environment's values`() = runTest {
        val leaked = failures.keys.flatMap { failure ->
            commands.keys.flatMap { command ->
                listOf(worktree, "/srv/group").flatMap { cwd ->
                    values.mapNotNull { variable ->
                        val logged = loggedFor(variable, cwd, failures.getValue(failure), command)
                        val pieces = Regex("made-up[\\w-]*").findAll(variable.second).map { it.value }.filter { it in logged }.toList()
                        "${variable.first} in $cwd, $command, $failure: $logged".takeIf { pieces.isNotEmpty() }
                    }
                }
            }
        }

        assertTrue(leaked.isEmpty(), leaked.joinToString("\n\n"))
    }

    @Test
    fun `a short value doesn't uncover the folders and names Herdr mentions`() = runTest {
        val answers = listOf(
            "Couldn't read '/srv/private/customer/config' for main-repo on feature/TASK-9 in $worktree",
            "Couldn't open file:///srv/private/customer/config",
            "at start of open($worktree) for main-repo on feature/TASK-9",
        )
        val pieces = listOf("srv", "private", "customer", "config", "main", "repo", "feature", "TASK", "projects", "worktrees")
        val leaked = listOf("made-up-absent", "/", " ", "'", "-", "=", "/srv", "/home/dev", "TASK", "repo", "e", "read ", "le", " of ").flatMap { value ->
            answers.mapNotNull { answer ->
                val logged = loggedFor("SHORT" to value, worktree, { CommandResult(it, 2, "", answer) }, "pane split")
                "'$value': $logged".takeIf { pieces.any { piece -> piece in logged } }
            }
        }

        assertTrue(leaked.isEmpty(), leaked.joinToString("\n\n"))
    }
}
