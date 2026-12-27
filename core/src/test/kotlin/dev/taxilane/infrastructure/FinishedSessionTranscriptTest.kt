package dev.taxilane.infrastructure

import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.success
import dev.taxilane.domain.model.AgentSessionRecord
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.usecase.AgentSearch
import dev.taxilane.domain.usecase.DetectRunningAgentsUseCase
import dev.taxilane.domain.usecase.ReadAgentActivityUseCase
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class FinishedSessionTranscriptTest {

    private val root: Path = Files.createTempDirectory("finished-session").toRealPath()
    private val worktree: Path = root.resolve("TASK-1").also { it.resolve(".git").createDirectories() }
    private val transcript: Path = root.resolve("s1.jsonl")
    private val store = FileAgentSessionStore(root.resolve("folder-sessions"))
    private val finishedAt = System.currentTimeMillis() - 600_000

    @AfterTest
    fun cleanUp() {
        root.toFile().deleteRecursively()
    }

    private fun entry(type: String, millis: Long, extra: String = "") =
        """{"type":"$type"$extra,"timestamp":"${Instant.ofEpochMilli(millis)}"}""" + "\n"

    private fun finishedThen(vararg later: String) {
        transcript.writeText(entry("assistant", finishedAt - 200) + later.joinToString(""))
        store.write(worktree.toString(), AgentSessionRecord("s1", "claude", AgentState.DONE, finishedAt, transcript.toString(), 500L))
    }

    private fun recorded() = ReadAgentActivityUseCase(store, isAlive = { true })(worktree.toString())

    private suspend fun detected(): AgentState? {
        val executor = FakeShellCommandExecutor { command ->
            when (command.last()) {
                "pid=,comm=" -> success(command, stdout = "500 claude")
                "500" -> success(command, stdout = "p500\ncclaude\nfcwd\nn$worktree")
                else -> success(command)
            }
        }
        val search = AgentSearch(listOf("claude"), listOf(Worktree(path = worktree.toString(), branch = "feature/TASK-1")))
        return DetectRunningAgentsUseCase(executor, sessionStore = store)(listOf(search)).getOrThrow().getValue(worktree.toString()).single().state
    }

    @Test
    fun `a finished session stays done when Claude Code writes a summary for the user who is away`() = runTest {
        finishedThen(entry("system", finishedAt + 180_000, ""","subtype":"away_summary""""), """{"type":"ai-title"}""" + "\n")

        assertEquals(AgentState.DONE, recorded())
        assertEquals(AgentState.DONE, detected())
    }

    @Test
    fun `a finished session works again when a background command starts a turn`() = runTest {
        finishedThen(entry("user", finishedAt + 180_000))

        assertEquals(AgentState.WORKING, recorded())
        assertEquals(AgentState.WORKING, detected())
    }
}
