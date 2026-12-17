package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.io.HerdrClient
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AppLanguage
import dev.taxilane.domain.model.HerdrAgent
import dev.taxilane.domain.model.HerdrPaneMetadata
import dev.taxilane.domain.model.WorktreeError
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HerdrAgentStateReporterTest {

    private val pane = "w1:p1"
    private val session = "session-1"

    private fun reporter(herdr: HerdrClient, shells: List<Boolean?> = listOf(false), language: AppLanguage = AppLanguage.ENGLISH): HerdrAgentStateReporter {
        var checks = 0
        return HerdrAgentStateReporter(herdr, { language }) { shells[minOf(checks++, shells.lastIndex)] }
    }

    private fun claude(state: AgentState?, shown: String?, paneId: String = pane, sessionId: String? = session) =
        HerdrAgent("claude", state, "/home/dev/projects/TASK-1", paneId, displayAgent = shown, sessionId = sessionId)

    private fun hook(state: AgentState?, pid: Long? = 4242, paneId: String = pane, sessionId: String? = session) = HerdrHookReport(paneId, sessionId, state, pid, 42)

    private fun FakeHerdrClient.reports() = reportedMetadata.map { Triple(it.paneId, it.label, it.sequence) } + clearedMetadata.map { Triple(it.first, "cleared", it.second) }

    @Test
    fun `the hook's state is reported to its pane with the event's time, in the app's language`() = runTest {
        val herdr = FakeHerdrClient()

        reporter(herdr, language = AppLanguage.SPANISH).report(hook(AgentState.DONE))

        assertEquals(listOf(HerdrPaneMetadata(pane, "claude", "terminado", 42)), herdr.reportedMetadata)
    }

    @Test
    fun `a working agent shows Herdr's own state in the app's language and an ended session clears the pane`() = runTest {
        val herdr = FakeHerdrClient()

        reporter(herdr, language = AppLanguage.SPANISH).report(hook(AgentState.WORKING))
        reporter(herdr).report(hook(null, pid = null))

        val translated = herdr.reportedMetadata.single()
        assertEquals(null, translated.displayAgent)
        assertEquals(mapOf("idle" to "inactivo", "working" to "trabajando", "blocked" to "te necesita", "done" to "terminado", "unknown" to "desconocido"), translated.stateLabels)
        assertEquals(listOf(pane to 42L), herdr.clearedMetadata)
    }

    @Test
    fun `the pane is found by Claude's session when it moved, and by its id otherwise`() = runTest {
        val moved = FakeHerdrClient(agents = listOf(claude(AgentState.DONE, null, paneId = "w1:p9"), claude(AgentState.DONE, null, paneId = "w2:p1", sessionId = "other")))
        val unknown = FakeHerdrClient(agents = listOf(claude(AgentState.DONE, null, paneId = "w2:p1", sessionId = "other")))
        val anonymous = FakeHerdrClient(agents = listOf(claude(AgentState.DONE, null, paneId = "w1:p9")))
        val unreadable = FakeHerdrClient(agentsFailure = WorktreeError.HerdrNotInstalled)

        reporter(moved).report(hook(AgentState.DONE))
        reporter(unknown).report(hook(AgentState.DONE))
        reporter(anonymous).report(hook(AgentState.DONE, sessionId = null))
        reporter(unreadable).report(hook(AgentState.DONE))

        assertEquals("w1:p9", moved.reportedMetadata.single().paneId)
        assertEquals(pane, unknown.reportedMetadata.single().paneId)
        assertEquals(pane, anonymous.reportedMetadata.single().paneId)
        assertEquals(pane, unreadable.reportedMetadata.single().paneId)
    }

    @Test
    fun `a pane that shows another Claude session gets nothing`() = runTest {
        val nested = FakeHerdrClient(agents = listOf(claude(AgentState.WORKING, null, sessionId = "outer")))
        val unnamed = FakeHerdrClient(agents = listOf(claude(AgentState.WORKING, null, sessionId = "outer")))

        reporter(nested).report(hook(AgentState.DONE))
        reporter(unnamed).report(hook(null, sessionId = null))

        assertTrue(nested.reports().isEmpty() && unnamed.reports().isEmpty())
    }

    @Test
    fun `a finished turn with a background shell is in background until the shell ends`() = runTest {
        val herdr = FakeHerdrClient(agents = listOf(claude(AgentState.DONE, "claude · in background")))

        reporter(herdr, shells = listOf(true, null, true, false)).report(hook(AgentState.DONE))

        assertEquals(listOf(Triple(pane, "in background", 42L), Triple(pane, "done", 43L)), herdr.reports())
        assertEquals(15_000L, testScheduler.currentTime)
    }

    @Test
    fun `a failed listing of background shells is in background until a listing says otherwise`() = runTest {
        val herdr = FakeHerdrClient(agents = listOf(claude(AgentState.DONE, "claude · in background")))

        reporter(herdr, shells = listOf(null, false)).report(hook(AgentState.DONE))

        assertEquals(listOf(Triple(pane, "in background", 42L), Triple(pane, "done", 43L)), herdr.reports())
    }

    @Test
    fun `a finished turn without a background shell or a known Claude process is done`() = runTest {
        val herdr = FakeHerdrClient()

        reporter(herdr).report(hook(AgentState.DONE))
        reporter(herdr, shells = listOf(true)).report(hook(AgentState.DONE, pid = null))

        assertEquals(listOf("done", "done"), herdr.reportedMetadata.map { it.label })
    }

    @Test
    fun `an agent that needs you goes back to Herdr's own state once Herdr sees it work after being blocked`() = runTest {
        val herdr = FakeHerdrClient(
            agents = listOf(claude(AgentState.WORKING, "claude · needs you")),
            laterAgents = listOf(
                listOf(claude(AgentState.WORKING, "claude · needs you")),
                null,
                listOf(claude(AgentState.BLOCKED, "claude · needs you")),
                listOf(claude(AgentState.WORKING, "claude · needs you")),
            ),
        )

        reporter(herdr).report(hook(AgentState.BLOCKED))

        assertEquals(listOf(Triple(pane, "needs you", 42L), Triple(pane, null, 43L)), herdr.reports())
        assertEquals(20_000L, testScheduler.currentTime)
    }

    @Test
    fun `an agent that needs you goes back to Herdr's own state at once when Herdr sees it stop`() = runTest {
        val herdr = FakeHerdrClient(agents = listOf(claude(AgentState.IDLE, "claude · needs you", paneId = "w1:p9")))

        val anonymous = FakeHerdrClient(agents = listOf(claude(AgentState.IDLE, "claude · needs you", sessionId = null)))

        reporter(herdr).report(hook(AgentState.BLOCKED))
        reporter(anonymous).report(hook(AgentState.BLOCKED, sessionId = null))

        assertEquals(listOf(Triple("w1:p9", "needs you", 42L), Triple("w1:p9", null, 43L)), herdr.reports())
        assertEquals(listOf(Triple(pane, "needs you", 42L), Triple(pane, null, 43L)), anonymous.reports())
    }

    @Test
    fun `the watch stops when a later report or the agent's exit replaces what it reported`() = runTest {
        val replaced = FakeHerdrClient(agents = listOf(claude(AgentState.WORKING, "claude · done")))
        val gone = FakeHerdrClient(laterAgents = listOf(emptyList()))

        reporter(replaced).report(hook(AgentState.BLOCKED))
        reporter(gone, shells = listOf(true, false)).report(hook(AgentState.DONE))

        assertEquals(listOf(Triple(pane, "needs you", 42L)), replaced.reports())
        assertEquals(listOf(Triple(pane, "in background", 42L)), gone.reports())
    }

    @Test
    fun `the watch gives up after twelve hours`() = runTest {
        val herdr = FakeHerdrClient(agents = listOf(claude(AgentState.BLOCKED, "claude · needs you")))

        reporter(herdr).report(hook(AgentState.BLOCKED))

        assertEquals(listOf(Triple(pane, "needs you", 42L)), herdr.reports())
        assertEquals(12 * 60 * 60 * 1_000L, testScheduler.currentTime)
    }

    @Test
    fun `nothing is watched when the report fails or hangs, or Herdr isn't installed`() = runTest {
        val failing = FakeHerdrClient(metadataFailure = WorktreeError.HerdrNotInstalled, agents = listOf(claude(AgentState.IDLE, "claude · needs you")))
        val hanging = object : HerdrClient by FakeHerdrClient() {
            override suspend fun reportPaneMetadata(metadata: HerdrPaneMetadata) = awaitCancellation()
        }
        val missing = FakeHerdrClient()
        val notInstalled = object : HerdrClient by missing {
            override fun isInstalled() = false
        }

        reporter(failing).report(hook(AgentState.BLOCKED))
        reporter(hanging).report(hook(AgentState.BLOCKED))
        reporter(notInstalled).report(hook(AgentState.BLOCKED))
        reporter(notInstalled).report(hook(null))

        assertEquals(5_000L, testScheduler.currentTime)
        assertTrue(failing.reports().isEmpty() && missing.reports().isEmpty())
    }
}
