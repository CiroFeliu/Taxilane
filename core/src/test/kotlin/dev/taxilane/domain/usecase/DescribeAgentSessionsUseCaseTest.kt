package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakeOrcaClient
import dev.taxilane.domain.io.HerdrClient
import dev.taxilane.domain.model.AgentSessionDetails
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.ClaudeSessionRef
import dev.taxilane.domain.model.HerdrTab
import dev.taxilane.domain.model.OrcaPane
import dev.taxilane.domain.model.OrcaTerminal
import dev.taxilane.domain.model.OrcaWorkspace
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.WorktreeError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class DescribeAgentSessionsUseCaseTest {

    private val path = "/projects/main-repo"
    private val other = "/projects/other"
    private val workspace = OrcaWorkspace.Worktree(path)
    private val herdr = FakeHerdrClient()
    private var time = 100_000L

    private fun describe(client: HerdrClient = herdr, orca: FakeOrcaClient = FakeOrcaClient()) = DescribeAgentSessionsUseCase(client, orca) { time }

    private suspend fun DescribeAgentSessionsUseCase.of(vararg agents: Pair<String, List<RunningAgent>>): Map<String, List<RunningAgent>> =
        invoke(AgentDetection.of(agents.toMap())).agents

    private suspend fun DescribeAgentSessionsUseCase.titles(vararg agents: RunningAgent) = of(path to agents.toList()).getValue(path).map { it.details.title }

    private suspend fun DescribeAgentSessionsUseCase.since(agent: RunningAgent) = of(path to listOf(agent)).getValue(path).single().details.stateSince

    private fun claude(id: Int, tab: String? = "w1:t$id", terminal: String? = null, name: String? = "my-app-$id") = RunningAgent(
        "claude",
        AgentState.WORKING,
        herdrPaneId = "w1:p$id",
        sessions = listOfNotNull(name?.let { ClaudeSessionRef(it, id.toLong()) }),
        details = AgentSessionDetails(herdrTabId = tab, terminalTitle = terminal),
    )

    private fun inOrca(id: Int, guessed: Boolean = true) = RunningAgent(
        "claude",
        AgentState.WORKING,
        sessions = listOf(ClaudeSessionRef("my-app-$id", id.toLong())),
        details = AgentSessionDetails(orcaPane = OrcaPane(workspace, "t$id:l$id"), guessed = guessed),
    )

    @Test
    fun `a titled tab names its session`() = runTest {
        herdr.openTabs = listOf(HerdrTab("w1:t1", "Release notes"), HerdrTab("w1:t2", "2"), HerdrTab("w1:t3", ""))

        assertEquals(
            listOf("Release notes", "Prepare the release", "my-app-3", "my-app-4"),
            describe().titles(claude(1, terminal = "Anything"), claude(2, terminal = "Prepare the release"), claude(3), claude(4)),
        )
    }

    @Test
    fun `a terminal title that only names the agent counts as none`() = runTest {
        assertEquals(listOf("my-app-1", null), describe().titles(claude(1, terminal = "Claude Code"), claude(2, terminal = "claude", name = null)))
    }

    @Test
    fun `sessions that share a titled tab are told apart`() = runTest {
        herdr.openTabs = listOf(HerdrTab("w1:t1", "Release notes"))

        assertEquals(
            listOf("Release notes · my-app-1", "Release notes · Docs", "Release notes"),
            describe().titles(claude(1), claude(2, tab = "w1:t1", terminal = "Docs", name = null), claude(3, tab = "w1:t1", name = null)),
        )
    }

    @Test
    fun `a session matched only by urgency never takes its process's name`() = runTest {
        val guessed = RunningAgent("claude", sessions = listOf(ClaudeSessionRef("my-app", 1)), herdrAppTerminal = "a", details = AgentSessionDetails(guessed = true))

        assertEquals(listOf(null, null), describe().titles(guessed, guessed.copy(herdrAppTerminal = "b")))
    }

    @Test
    fun `an Orca session is named by its terminal`() = runTest {
        val terminals = listOf(OrcaTerminal("a", path, "Docs", "t1:l1"), OrcaTerminal("b", path, null, "t2:l2"), OrcaTerminal("c", path, "lost"))

        assertEquals(listOf("Docs", null, "my-app-3"), describe(orca = FakeOrcaClient(terminals = mapOf(path to terminals))).titles(inOrca(1), inOrca(2), inOrca(3, guessed = false)))
    }

    @Test
    fun `nothing is read or named with one session per worktree`() = runTest {
        val orca = FakeOrcaClient()

        val agents = describe(orca = orca).of(path to listOf(claude(1)), other to listOf(inOrca(2)))

        assertEquals(listOf(null, null), agents.values.flatten().map { it.details.title })
        assertEquals(0, herdr.tabListings)
        assertEquals(emptyList(), orca.terminalLookups)
    }

    @Test
    fun `tabs that can't be read keep their last titles and wait before asking again`() = runTest {
        herdr.openTabs = listOf(HerdrTab("w1:t1", "Release notes"))
        val describe = describe()
        describe.titles(claude(1), claude(2))
        herdr.tabsFailure = WorktreeError.HerdrNotInstalled

        assertEquals(listOf("Release notes", "my-app-2"), describe.titles(claude(1), claude(2)))
        time += 29_999
        describe.titles(claude(1), claude(2))
        assertEquals(2, herdr.tabListings)

        time += 1
        herdr.tabsFailure = null
        herdr.openTabs = listOf(HerdrTab("w1:t1", "Changelog"))
        assertEquals(listOf("Changelog", "my-app-2"), describe.titles(claude(1), claude(2)))
    }

    @Test
    fun `terminals that can't be read wait before asking again`() = runTest {
        val orca = FakeOrcaClient(terminalsFailure = WorktreeError.OrcaNotStarted)
        val describe = describe(orca = orca)

        assertEquals(listOf(null, null), describe.titles(inOrca(1), inOrca(2)))
        describe.titles(inOrca(1), inOrca(2))
        assertEquals(1, orca.terminalLookups.size)

        time += 30_000
        describe.titles(inOrca(1), inOrca(2))
        assertEquals(2, orca.terminalLookups.size)
    }

    @Test
    fun `a slow read is given up`() = runTest {
        val slow = object : HerdrClient by herdr {
            override suspend fun listTabs(): List<HerdrTab> = awaitCancellation()
        }

        assertEquals(listOf("my-app-1", "my-app-2"), describe(slow).titles(claude(1), claude(2)))
        assertEquals(2_000, testScheduler.currentTime)
    }

    @Test
    fun `a cancelled read isn't taken as a failure`() = runTest {
        herdr.tabsFailure = CancellationException("stop")
        val describe = describe()

        describe.titles(claude(1), claude(2))
        describe.titles(claude(1), claude(2))

        assertEquals(2, herdr.tabListings)
    }

    @Test
    fun `a time the source reports is kept`() = runTest {
        assertEquals(500, describe().since(claude(1).copy(details = AgentSessionDetails(stateSince = 500))))
    }

    @Test
    fun `a change the app sees starts the count`() = runTest {
        val describe = describe()

        assertEquals(null, describe.since(claude(1)))
        assertEquals(null, describe.since(claude(1)))
        assertEquals(100_000, describe.since(claude(1).copy(state = AgentState.DONE)))
        time += 60_000
        assertEquals(100_000, describe.since(claude(1).copy(state = AgentState.IDLE)))
        assertEquals(100_000, describe.since(claude(1).copy(state = AgentState.BACKGROUND)))
        assertEquals(160_000, describe.since(claude(1).copy(state = AgentState.BLOCKED)))
    }

    @Test
    fun `a state that was unknown gives no time`() = runTest {
        val describe = describe()
        describe.since(claude(1))

        assertEquals(null, describe.since(claude(1).copy(state = null)))
        assertEquals(null, describe.since(claude(1)))
    }

    @Test
    fun `sessions are followed by their terminal, their process or their name`() = runTest {
        val describe = describe()
        val agents = listOf(
            RunningAgent("claude", AgentState.WORKING, herdrAppTerminal = "a"),
            inOrca(1),
            RunningAgent("claude", AgentState.WORKING, pid = 7),
            RunningAgent("codex", AgentState.WORKING),
        )
        describe.of(path to agents)

        val changed = describe.of(path to agents.mapIndexed { index, agent -> if (index % 2 == 0) agent.copy(state = AgentState.DONE) else agent })

        assertEquals(listOf(100_000L, null, 100_000L, null), changed.getValue(path).map { it.details.stateSince })
    }

    @Test
    fun `a read that failed in between keeps the count`() = runTest {
        val describe = describe()
        val codex = RunningAgent("codex", AgentState.WORKING, herdrPaneId = "w1:p1")
        val done = codex.copy(state = AgentState.DONE)
        describe.since(codex)
        assertEquals(100_000, describe.since(done))

        time += 30_000
        assertEquals(null, describe.since(RunningAgent("codex")))
        describe.of()
        time += 30_000
        assertEquals(100_000, describe.since(done))
    }

    @Test
    fun `nothing is counted after a long time without checks`() = runTest {
        val describe = describe()
        describe.since(claude(1))
        time += 120_001

        assertEquals(null, describe.since(claude(1).copy(state = AgentState.DONE)))
    }

    @Test
    fun `a finished turn keeps its time when its background command ends`() = runTest {
        val describe = describe()
        fun reported(state: AgentState, since: Long) = claude(1).copy(state = state, details = AgentSessionDetails(stateSince = since))

        assertEquals(500, describe.since(reported(AgentState.BACKGROUND, 500)))
        assertEquals(500, describe.since(reported(AgentState.DONE, 900)))
        assertEquals(500, describe.since(reported(AgentState.IDLE, 900)))
        assertEquals(1_500, describe.since(reported(AgentState.IDLE, 1_500)))
        assertEquals(2_000, describe.since(reported(AgentState.WORKING, 2_000)))
        assertEquals(2_500, describe.since(reported(AgentState.BACKGROUND, 2_500)))
        assertEquals(2_700, describe.since(reported(AgentState.BACKGROUND, 2_700)))
    }

    @Test
    fun `a time reported later replaces the one the app counted`() = runTest {
        val describe = describe()
        val timed = claude(1).copy(details = AgentSessionDetails(stateSince = 700))

        describe.since(claude(1))
        assertEquals(700, describe.since(timed))
        assertEquals(700, describe.since(timed.copy(state = null)))
        assertEquals(700, describe.since(timed.copy(state = null)))
        assertEquals(700, describe.since(timed))
    }

    @Test
    fun `sessions that can't be told apart keep the time each one reports`() = runTest {
        val agents = listOf(100L, 200L).map { RunningAgent("codex", AgentState.WORKING, details = AgentSessionDetails(stateSince = it)) }

        assertEquals(listOf<Long?>(100, 200), describe().of(path to agents).getValue(path).map { it.details.stateSince })
    }

    @Test
    fun `an Orca terminal without a title of its own doesn't name its session`() = runTest {
        val terminals = listOf(OrcaTerminal("a", path, "Terminal 1", "t1:l1"), OrcaTerminal("b", path, "✳ Claude Code", "t2:l2"), OrcaTerminal("c", path, "✳ Docs", "t3:l3"))
        val sessions = (1..3).map { inOrca(it, guessed = false) }.toTypedArray()

        assertEquals(listOf("my-app-1", "my-app-2", "Docs"), describe(orca = FakeOrcaClient(terminals = mapOf(path to terminals))).titles(*sessions))
    }
}
