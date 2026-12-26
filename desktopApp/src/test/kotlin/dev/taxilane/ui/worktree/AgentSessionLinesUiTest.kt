package dev.taxilane.ui.worktree

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.taxilane.HerdrAppUseCases
import dev.taxilane.HerdrUseCases
import dev.taxilane.OrcaUseCases
import dev.taxilane.WorktreeUseCases
import dev.taxilane.domain.FakeShellPreferenceRepository
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.success
import dev.taxilane.domain.model.AgentSessionDetails
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AgentStateSource
import dev.taxilane.domain.model.GroupedView
import dev.taxilane.domain.model.Grouping
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.MultirepoDeclaration
import dev.taxilane.domain.model.OrcaPane
import dev.taxilane.domain.model.OrcaTerminalNotFound
import dev.taxilane.domain.model.OrcaWorkspace
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.usecase.AgentDetection
import dev.taxilane.ui.actions.OpenTarget
import dev.taxilane.ui.multirepo.multirepoMemberships
import dev.taxilane.ui.shell.LocalAppMessages
import dev.taxilane.ui.shell.rememberAppMessages
import dev.taxilane.ui.worktree.inspector.AgentSection
import kotlinx.coroutines.awaitCancellation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class AgentSessionLinesUiTest {

    private val divergence = listOf("git", "rev-list", "--left-right", "--count", "origin/main...HEAD")
    private val unmerged: (List<String>) -> CommandResult? = { command -> if (command == divergence) success(command, "0\t1\n") else null }
    private val path = "/home/dev/projects/app-TASK-1"
    private val single = "/home/dev/projects/app-loose"
    private val app = FakeWorktreeRepository("app", listOf(path to "feature/TASK-1", single to "feature/loose"), unmerged)
    private val api = FakeWorktreeRepository("api", listOf("/home/dev/projects/api-TASK-1" to "feature/TASK-1"), unmerged)
    private val pane = OrcaPane(OrcaWorkspace.Worktree(path), "t1:l1")
    private val focused = mutableListOf<Any>()
    private val preferences = FakeShellPreferenceRepository()

    private val release = RunningAgent("claude", AgentState.BLOCKED, herdrPaneId = "w1:p1", details = AgentSessionDetails(title = "Release notes"))
    private val docs = RunningAgent("claude", AgentState.WORKING, herdrPaneId = "w1:p2", details = AgentSessionDetails(title = "Docs", stateSince = 0))
    private val inOrca = RunningAgent("claude", AgentState.WORKING, stateSource = AgentStateSource.ORCA, details = AgentSessionDetails(title = "Orca one", orcaPane = pane))
    private val inApp = RunningAgent("claude", AgentState.WORKING, herdrAppTerminal = "h1", details = AgentSessionDetails(title = "App one"))
    private val loose = RunningAgent("codex", AgentState.WORKING)

    private fun board(vararg agents: RunningAgent, repositories: List<FakeWorktreeRepository> = listOf(app), orcaFocus: Result<Unit> = Result.success(Unit)) =
        WorktreeBoard(
            useCasesFor = { config -> useCases(repositories.first { it.config.baseRepositoryPath == config.baseRepositoryPath }, agents.toList(), orcaFocus) },
            detectAgents = { AgentDetection.of(emptyMap()) },
            preferences = preferences,
        ).also {
            it.syncCatalog(repositories.map { repository -> repository.project })
            it.show(null)
        }

    private fun useCases(repository: FakeWorktreeRepository, agents: List<RunningAgent>, orcaFocus: Result<Unit>): WorktreeUseCases =
        repository.useCases().copy(
                detectAgents = { AgentDetection.of(mapOf(path to agents, single to listOf(release))) },
                herdr = HerdrUseCases.NONE.copy(focusAgent = { focused += it; Result.success(Unit) }),
                herdrApp = HerdrAppUseCases.NONE.copy(open = { _, _, terminal -> focused += terminal!!; Result.failure(WorktreeError.HerdrNotInstalled) }),
                orca = OrcaUseCases.NONE.copy(focus = { focused += it; orcaFocus }),
        )

    private fun ComposeUiTest.show(board: WorktreeBoard, width: Dp = 1000.dp) {
        setContent {
            CompositionLocalProvider(LocalAppMessages provides rememberAppMessages()) {
                MaterialTheme {
                    Box(Modifier.size(width, 700.dp)) { WorktreeScreen(board, onOpenProjectSettings = {}, onSeeAll = {}, onOpenMachine = {}, onOpenGroup = {}) }
                }
            }
        }
        waitUntil(timeoutMillis = 5_000) { board.isCatalogLoaded && board.holder("app")!!.agents?.get(path) != null }
    }

    private fun ComposeUiTest.line(name: String) = onNode(hasTestTag(SESSION_LINE_TAG) and (hasText(name) or hasAnyDescendant(hasText(name))))

    private fun lineNames(board: WorktreeBoard) = listItems(board).filterIsInstance<ListItem.SessionLine>().map { sessionName(it.agent) }

    @Test
    fun `a row with several sessions expands into their lines and is remembered`() = runComposeUiTest {
        val board = board(docs, release)
        show(board)
        val refs = board.visibleRefs()

        onAllNodesWithTag(SESSION_LINE_TAG).assertCountEquals(0)
        onNodeWithTag(SESSIONS_TOGGLE_TAG, useUnmergedTree = true).performClick()
        waitForIdle()

        onAllNodesWithTag(SESSION_LINE_TAG).assertCountEquals(2)
        assertEquals(listOf("Release notes", "Docs"), lineNames(board))
        assertEquals(refs, board.visibleRefs())
        assertEquals(setOf(path), preferences.expandedSessions)
        assertTrue(path in board(docs, release).expandedSessions)

        onNodeWithTag(SESSIONS_TOGGLE_TAG, useUnmergedTree = true).performClick()
        waitForIdle()
        onAllNodesWithTag(SESSION_LINE_TAG).assertCountEquals(0)
    }

    @Test
    fun `one session has no toggle even when its row was expanded`() = runComposeUiTest {
        preferences.expandedSessions = setOf(path, single)
        val board = board(docs)
        show(board)

        onAllNodesWithTag(SESSIONS_TOGGLE_TAG, useUnmergedTree = true).assertCountEquals(0)
        onAllNodesWithTag(SESSION_LINE_TAG).assertCountEquals(0)

        runOnIdle { board.holder("app")!!.applyAgents(mapOf(path to listOf(docs, release))) }
        waitForIdle()
        onAllNodesWithTag(SESSION_LINE_TAG).assertCountEquals(2)
    }

    @Test
    fun `clicking a line selects its worktree and focuses that session`() = runComposeUiTest {
        preferences.expandedSessions = setOf(path)
        val board = board(release, docs, inOrca, inApp, loose)
        show(board)

        line("Docs").performClick()
        waitUntil(timeoutMillis = 5_000) { focused == listOf<Any>("w1:p2") }
        assertEquals(WorktreeRef("app", path), board.selected)

        line("Orca one").performClick()
        waitUntil(timeoutMillis = 5_000) { focused.last() == pane }
        line("App one").performClick()
        waitUntil(timeoutMillis = 5_000) { focused.last() == "h1" }

        line("Codex").performClick()
        waitForIdle()
        assertEquals(3, focused.size)
    }

    @Test
    fun `a session whose terminal is gone leaves its error on the worktree`() = runComposeUiTest {
        preferences.expandedSessions = setOf(path)
        val board = board(release, inOrca, orcaFocus = Result.failure(OrcaTerminalNotFound()))
        show(board)

        line("Orca one").performClick()

        waitUntil(timeoutMillis = 5_000) { board.holder("app")!!.actionErrors[path] != null }
        assertIs<OrcaTerminalNotFound>(board.holder("app")!!.actionErrors[path])
        assertEquals(listOf<Any>(pane), focused)
    }

    @Test
    fun `enter on a focused line goes to its session and not to the most urgent one`() = runComposeUiTest {
        preferences.expandedSessions = setOf(path)
        val board = board(release, docs)
        show(board)
        runOnIdle { board.select(WorktreeRef("app", path)) }
        waitForIdle()

        line("Docs").requestFocus()
        line("Docs").performKeyInput { pressKey(Key.Enter) }

        waitUntil(timeoutMillis = 5_000) { focused.isNotEmpty() }
        waitForIdle()
        assertEquals(listOf<Any>("w1:p2"), focused)
    }

    @Test
    fun `enter after moving the selection goes to the selected worktree`() = runComposeUiTest {
        preferences.expandedSessions = setOf(path)
        val board = board(docs, inApp)
        show(board)
        runOnIdle { board.select(WorktreeRef("app", path)) }
        waitForIdle()
        line("Docs").requestFocus()

        line("Docs").performKeyInput { pressKey(Key.DirectionUp); pressKey(Key.DirectionDown); pressKey(Key.DirectionDown) }
        runOnIdle { board.select(WorktreeRef("app", single)) }
        line("Docs").performKeyInput { pressKey(Key.Enter) }

        waitUntil(timeoutMillis = 5_000) { focused == listOf<Any>("w1:p1") }
        assertEquals(WorktreeRef("app", single), board.selected)
    }

    @Test
    fun `a session is focused once while it is being focused`() = runComposeUiTest {
        val board = board(release, docs)
        show(board)
        val holder = board.holder("app")!!
        val worktree = holder.worktrees.single { it.path == path }

        runOnIdle {
            holder.openings.open(OpenTarget.ORCA, path) { awaitCancellation() }
            holder.focus(worktree, sessionFocusTarget(inOrca)!!)
        }
        waitForIdle()

        assertTrue(focused.isEmpty())
    }

    @Test
    fun `the lines follow their row in every grouping and inside a change`() = runComposeUiTest {
        preferences.expandedSessions = setOf(path)
        val board = board(release, docs, repositories = listOf(app, api))
        val product = Multirepo(
            "/home/dev/projects/product",
            MultirepoDeclaration(repos = mapOf("app" to app.base, "api" to api.base), worktreesRoot = "../product-worktrees"),
            approved = true,
        )
        show(board)

        fun assertLinesAfterRow() {
            waitForIdle()
            val items = listItems(board)
            val first = items.indexOfFirst { it is ListItem.SessionLine }
            assertEquals(listOf("Release notes", "Docs"), lineNames(board))
            assertTrue(items[first - 1].key.endsWith(path))
            assertEquals(items.size, items.map { it.key }.distinct().size)
        }

        Grouping.entries.filter { it in board.groupingOptions }.forEach { grouping ->
            runOnIdle { board.updateGrouping(grouping) }
            assertLinesAfterRow()
        }
        runOnIdle { board.syncMultirepos(multirepoMemberships(listOf(product), board.projects)) }
        runOnIdle { board.showMultirepo(product.folder) }
        listOf(Grouping.BY_CHANGE, Grouping.BY_STATE).forEach { grouping ->
            runOnIdle { board.updateGrouping(grouping) }
            assertLinesAfterRow()
        }
        runOnIdle { board.show(null, GroupedView.ACTIVE) }
        runOnIdle { board.updateGrouping(Grouping.BY_STATE) }
        waitForIdle()
        assertEquals(emptyList(), lineNames(board))
        runOnIdle { board.select(WorktreeRef("app", path)) }
        assertLinesAfterRow()
    }

    @Test
    fun `sessions that can't be told apart get lines of their own`() = runComposeUiTest {
        preferences.expandedSessions = setOf(path)
        val board = board(loose, loose)
        show(board, width = 560.dp)

        onAllNodesWithTag(SESSION_LINE_TAG).assertCountEquals(2)
        assertEquals(listOf("Codex", "Codex"), lineNames(board))
    }

    @Test
    fun `the agent section names the sessions only when there are several`() = runComposeUiTest {
        val worktree = Worktree(path, "feature/TASK-1")
        val agents = mutableStateOf(listOf(release, docs))
        setContent { MaterialTheme { AgentSection(worktree, mapOf(path to agents.value), null, "Claude Code · Herdr") } }

        onAllNodesWithText("Release notes").assertCountEquals(1)
        onAllNodesWithText("Docs").assertCountEquals(1)

        runOnIdle { agents.value = listOf(release) }
        waitForIdle()
        onAllNodesWithText("Release notes").assertCountEquals(0)
    }
}
