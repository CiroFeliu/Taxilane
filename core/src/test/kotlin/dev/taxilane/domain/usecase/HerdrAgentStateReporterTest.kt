package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.InMemoryFileManager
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
        return HerdrAgentStateReporter(herdr, { language }, HerdrWatchClaims(InMemoryFileManager(), "/home/dev/.taxilane/herdr-watches")) { shells[minOf(checks++, shells.lastIndex)] }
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
    fun `a turn that waits for a subagent without a known Claude process is done once the pane is quiet`() = runTest {
        val herdr = FakeHerdrClient(agents = listOf(claude(AgentState.IDLE, "claude · in background")))

        reporter(herdr).report(hook(AgentState.DONE, pid = null).copy(backgroundAgents = true))

        assertEquals(listOf(Triple(pane, "in background", 42L), Triple(pane, "done", 43L)), herdr.reports())
    }

    @Test
    fun `a turn that ends while the background shells can't be listed is done`() = runTest {
        val herdr = FakeHerdrClient(agents = listOf(claude(AgentState.DONE, null)))

        reporter(herdr, shells = listOf(null)).report(hook(AgentState.DONE))

        assertEquals(listOf(Triple(pane, "done", 42L)), herdr.reports())
        assertEquals(0L, testScheduler.currentTime)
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

    private val needsYou = "claude · needs you"
    private val inBackground = "claude · in background"

    private fun showing(shown: String, vararg states: AgentState?) = FakeHerdrClient(
        agents = listOf(claude(AgentState.WORKING, shown)),
        laterAgents = states.map { state -> state?.let { listOf(claude(it, shown)) } },
    )

    @Test
    fun `a permission prompt resolved before Herdr was seen blocked stops needing you after two working checks`() = runTest {
        val herdr = showing(needsYou, AgentState.WORKING)

        reporter(herdr).report(hook(AgentState.BLOCKED).copy(permissionPrompt = true))

        assertEquals(listOf(Triple(pane, "needs you", 42L), Triple(pane, null, 43L)), herdr.reports())
        assertEquals(10_000L, testScheduler.currentTime)
    }

    @Test
    fun `a failed read between two working checks of a permission prompt neither counts nor restarts them`() = runTest {
        val herdr = showing(needsYou, AgentState.WORKING, null, AgentState.WORKING)

        reporter(herdr).report(hook(AgentState.BLOCKED).copy(permissionPrompt = true))

        assertEquals(listOf(Triple(pane, "needs you", 42L), Triple(pane, null, 43L)), herdr.reports())
        assertEquals(15_000L, testScheduler.currentTime)
    }

    @Test
    fun `a permission prompt Herdr sees late needs you until it is answered`() = runTest {
        val herdr = showing(needsYou, AgentState.WORKING, AgentState.BLOCKED, AgentState.BLOCKED, AgentState.WORKING)

        reporter(herdr).report(hook(AgentState.BLOCKED).copy(permissionPrompt = true))

        assertEquals(listOf(Triple(pane, "needs you", 42L), Triple(pane, null, 43L)), herdr.reports())
        assertEquals(20_000L, testScheduler.currentTime)
    }

    @Test
    fun `a notification that isn't a permission prompt needs you however long Herdr says working`() = runTest {
        val herdr = showing(needsYou, AgentState.WORKING)

        reporter(herdr).report(hook(AgentState.BLOCKED))

        assertEquals(listOf(Triple(pane, "needs you", 42L)), herdr.reports())
    }

    @Test
    fun `a turn that ends with a subagent running is in background while Herdr says working`() = runTest {
        val herdr = showing(inBackground, AgentState.WORKING)
        val withoutProcess = showing(inBackground, AgentState.WORKING)

        reporter(herdr).report(hook(AgentState.DONE).copy(backgroundAgents = true))
        reporter(withoutProcess).report(hook(AgentState.DONE, pid = null).copy(backgroundAgents = true))

        assertEquals(listOf(Triple(pane, "in background", 42L)), herdr.reports())
        assertEquals(listOf(Triple(pane, "in background", 42L)), withoutProcess.reports())
    }

    @Test
    fun `a turn whose subagent stopped is done after two checks in a row without work`() = runTest {
        val herdr = showing(inBackground, AgentState.IDLE, AgentState.WORKING, AgentState.DONE, AgentState.IDLE)

        reporter(herdr).report(hook(AgentState.DONE).copy(backgroundAgents = true))

        assertEquals(listOf(Triple(pane, "in background", 42L), Triple(pane, "done", 43L)), herdr.reports())
        assertEquals(20_000L, testScheduler.currentTime)
    }

    @Test
    fun `a subagent waiting on a prompt is still in background`() = runTest {
        val herdr = showing(inBackground, AgentState.BLOCKED, AgentState.BLOCKED, AgentState.IDLE, AgentState.IDLE)

        reporter(herdr).report(hook(AgentState.DONE).copy(backgroundAgents = true))

        assertEquals(listOf(Triple(pane, "in background", 42L), Triple(pane, "done", 43L)), herdr.reports())
        assertEquals(20_000L, testScheduler.currentTime)
    }

    @Test
    fun `a subagent is still in background while Herdr can't tell the agent's state`() = runTest {
        val herdr = FakeHerdrClient(agents = listOf(claude(null, inBackground)))

        reporter(herdr).report(hook(AgentState.DONE).copy(backgroundAgents = true))

        assertEquals(listOf(Triple(pane, "in background", 42L)), herdr.reports())
    }

    @Test
    fun `an idle prompt leaves a pane in background to the report that watches it`() = runTest {
        val waiting = FakeHerdrClient(agents = listOf(claude(AgentState.WORKING, inBackground)))
        val interrupted = FakeHerdrClient(agents = listOf(claude(AgentState.IDLE, null), claude(AgentState.WORKING, inBackground, paneId = "w1:p2", sessionId = "other")))

        reporter(waiting).report(hook(AgentState.DONE).copy(idlePrompt = true))
        reporter(interrupted).report(hook(AgentState.DONE).copy(idlePrompt = true))

        assertEquals(emptyList(), waiting.reports())
        assertEquals(listOf(Triple(pane, "done", 42L)), interrupted.reports())
    }

    @Test
    fun `a turn with a shell and a subagent is done once both ended`() = runTest {
        val shellFirst = showing(inBackground, AgentState.WORKING, AgentState.WORKING, AgentState.IDLE, AgentState.IDLE)
        val subagentFirst = showing(inBackground, AgentState.IDLE)

        reporter(shellFirst, shells = listOf(false)).report(hook(AgentState.DONE).copy(backgroundAgents = true))
        val shellFirstEnd = testScheduler.currentTime
        reporter(subagentFirst, shells = listOf(true, false)).report(hook(AgentState.DONE).copy(backgroundAgents = true))

        assertEquals(listOf(Triple(pane, "in background", 42L), Triple(pane, "done", 43L)), shellFirst.reports())
        assertEquals(20_000L, shellFirstEnd)
        assertEquals(listOf(Triple(pane, "in background", 42L), Triple(pane, "done", 43L)), subagentFirst.reports())
        assertEquals(15_000L, testScheduler.currentTime - shellFirstEnd)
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
