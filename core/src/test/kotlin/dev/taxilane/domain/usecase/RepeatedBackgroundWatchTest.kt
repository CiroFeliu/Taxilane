package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AppLanguage
import dev.taxilane.domain.model.HerdrAgent
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class RepeatedBackgroundWatchTest {

    private val pane = "w1:p1"
    private val session = "session-1"
    private val watches = "/home/dev/.taxilane/herdr-watches"
    private val inBackground = HerdrAgent("claude", AgentState.DONE, "/home/dev/projects/TASK-1", pane, displayAgent = "claude · in background", sessionId = session)

    @Test
    fun `a second Stop still in background takes over the watch of the first`() = runTest {
        val herdr = FakeHerdrClient(agents = listOf(inBackground))
        val files = InMemoryFileManager()
        var shellRuns = true
        val shellChecks = mutableListOf<Long>()
        fun reporterOfItsOwnProcess() = HerdrAgentStateReporter(herdr, { AppLanguage.ENGLISH }, HerdrWatchClaims(files, watches)) {
            shellChecks += testScheduler.currentTime
            shellRuns
        }

        launch { reporterOfItsOwnProcess().report(HerdrHookReport(pane, session, AgentState.DONE, 4242, sequence = 42)) }
        advanceTimeBy(12_000)
        launch { reporterOfItsOwnProcess().report(HerdrHookReport(pane, session, AgentState.DONE, 4242, sequence = 50_000)) }
        advanceTimeBy(12_000)
        val checksWhileBothWatch = shellChecks.count { it > 12_000 }
        shellRuns = false
        advanceUntilIdle()

        assertEquals(
            listOf(Triple(pane, "in background", 42L), Triple(pane, "in background", 50_000L), Triple(pane, "done", 50_001L)),
            herdr.reportedMetadata.map { Triple(it.paneId, it.label, it.sequence) },
        )
        assertEquals(2, checksWhileBothWatch)
        assertEquals(emptyList(), files.listNames(watches).orEmpty())
    }

    @Test
    fun `a second Stop takes over the watch of a pane that moved in between, and of a session Herdr doesn't name`() = runTest {
        val moved = FakeHerdrClient(agents = listOf(inBackground), laterAgents = listOf(listOf(inBackground.copy(paneId = "w2:p1"))))
        val unnamed = FakeHerdrClient(agents = listOf(inBackground.copy(sessionId = null)))
        val files = InMemoryFileManager()
        var shellRuns = true
        fun reporter(herdr: FakeHerdrClient) = HerdrAgentStateReporter(herdr, { AppLanguage.ENGLISH }, HerdrWatchClaims(files, watches)) { shellRuns }

        launch { reporter(moved).report(HerdrHookReport(pane, session, AgentState.DONE, 4242, sequence = 42)) }
        launch { reporter(unnamed).report(HerdrHookReport(pane, null, AgentState.DONE, 4242, sequence = 42)) }
        advanceTimeBy(12_000)
        launch { reporter(moved).report(HerdrHookReport(pane, session, AgentState.DONE, 4242, sequence = 50_000)) }
        launch { reporter(unnamed).report(HerdrHookReport(pane, null, AgentState.DONE, 4242, sequence = 50_000)) }
        advanceTimeBy(12_000)
        shellRuns = false
        advanceUntilIdle()

        assertEquals(
            listOf(Triple(pane, "in background", 42L), Triple("w2:p1", "in background", 50_000L), Triple("w2:p1", "done", 50_001L)),
            moved.reportedMetadata.map { Triple(it.paneId, it.label, it.sequence) },
        )
        assertEquals(
            listOf(Triple(pane, "in background", 42L), Triple(pane, "in background", 50_000L), Triple(pane, "done", 50_001L)),
            unnamed.reportedMetadata.map { Triple(it.paneId, it.label, it.sequence) },
        )
    }

    @Test
    fun `a watch replaced while it lists the processes reports nothing`() = runTest {
        val herdr = FakeHerdrClient(agents = listOf(inBackground))
        val claims = HerdrWatchClaims(InMemoryFileManager(), watches)
        var listings = 0
        val reporter = HerdrAgentStateReporter(herdr, { AppLanguage.ENGLISH }, claims) {
            if (listings++ == 0) true else !claims.claim(session, 50_000)
        }

        reporter.report(HerdrHookReport(pane, session, AgentState.DONE, 4242, sequence = 42))

        assertEquals(listOf(Triple(pane, "in background", 42L)), herdr.reportedMetadata.map { Triple(it.paneId, it.label, it.sequence) })
    }
}
