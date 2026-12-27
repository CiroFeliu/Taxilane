package dev.taxilane.ui.worktree

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlin.test.assertNotNull
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.failure
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.success
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.MultirepoDeclaration
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.usecase.AgentDetection
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.multirepo.multirepoMemberships
import dev.taxilane.ui.shell.LocalAppMessages
import dev.taxilane.ui.shell.rememberAppMessages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import java.io.IOException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GroupCleanupTest {

    private val apiTask = "/home/dev/projects/api-TASK-1"
    private val webTask = "/home/dev/projects/web-TASK-1"
    private val removed = mutableListOf<String>()
    private val dispatcher = UnconfinedTestDispatcher()
    private val claude = listOf(RunningAgent("claude"))
    private var apiDetection = AgentDetection.NONE
    private var apiStatus = ""
    private var onRemove: () -> Unit = {}
    private var apiAhead = false
    private var apiStatusFails = false

    private val api = FakeWorktreeRepository("api", listOf(apiTask to "feature/TASK-1")) { command ->
        when {
            apiStatusFails && "status" in command -> failure(command, stderr = "unreadable")
            apiAhead && command.last() == "origin/main...HEAD" -> success(command, "0\t1\n")
            else -> respond(command, apiStatus)
        }
    }
    private val web = FakeWorktreeRepository("web", listOf(webTask to "feature/TASK-1")) { respond(it, "") }

    private fun respond(command: List<String>, status: String): CommandResult? = when {
        command.take(3) == listOf("git", "worktree", "remove") -> success(command).also {
            removed += command.last()
            onRemove()
        }
        "status" in command -> success(command, status)
        else -> null
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun groupBoard(): WorktreeBoard {
        val board = uiBoard(listOf(api, web)) { repository, useCases ->
            useCases.copy(detectAgents = { if (repository === api) apiDetection else AgentDetection.NONE })
        }
        val product = Multirepo(
            "/home/dev/projects/product",
            MultirepoDeclaration(repos = mapOf("api" to api.base, "web" to web.base), worktreesRoot = "../product-worktrees"),
            approved = true,
        )
        board.syncMultirepos(multirepoMemberships(listOf(product), board.projects))
        board.showMultirepo(product.folder)
        return board
    }

    private fun keptReason(board: WorktreeBoard): String? = board.holder("api")!!.cleanupAgents.keptGroup?.describe(EnglishStrings)

    private fun openedGroupCleanup(): WorktreeBoard = groupBoard().also { it.openGroupCleanup(it.changeView.groups.single()) }

    @Test
    fun `an agent that appears after the dialog opens keeps the whole group`() {
        val board = openedGroupCleanup()
        assertEquals(setOf(apiTask, webTask), board.cleanupOnly)
        apiDetection = AgentDetection.of(mapOf(apiTask to claude))

        board.confirmCleanup()

        assertEquals(emptyList(), removed)
        assertNull(board.cleanupSuccess)
        assertEquals(EnglishStrings.groupKeptWhole("claude running in api"), keptReason(board))
        assertFalse(board.isCleaningUp)
    }

    @Test
    fun `uncommitted changes that appear after the dialog opens keep the whole group`() {
        val board = openedGroupCleanup()
        apiStatus = " M notes.txt\n"

        board.confirmCleanup()

        assertEquals(emptyList(), removed)
        assertEquals(EnglishStrings.groupKeptWhole("api has uncommitted changes"), keptReason(board))
    }

    @Test
    fun `the last known agents keep the whole group when the check can't list the processes`() {
        val board = openedGroupCleanup()
        board.holder("api")!!.applyDetection(AgentDetection.of(mapOf(apiTask to claude)))
        apiDetection = AgentDetection.of(emptyMap(), IOException("No such file"))

        board.confirmCleanup()

        assertEquals(emptyList(), removed)
        assertEquals(EnglishStrings.groupKeptWhole("claude running in api"), keptReason(board))
        assertTrue(board.holder("api")!!.cleanupAgents.isUncheckedNoticeShown)
    }

    @Test
    fun `a worktree of the group that is already gone doesn't keep the others`() {
        val board = openedGroupCleanup()
        api.worktrees = emptyList()
        board.holder("api")!!.refresh()

        board.confirmCleanup()

        assertEquals(listOf(webTask), removed)
    }

    @Test
    fun `a cleanup that isn't of a group keeps only the worktree with the agent`() {
        val board = groupBoard()
        board.openCleanup()
        apiDetection = AgentDetection.of(mapOf(apiTask to claude))

        board.confirmCleanup()

        assertEquals(listOf(webTask), removed)
    }

    @Test
    fun `a status that can't be read or is no longer merged keeps the whole group and says so`() {
        val board = openedGroupCleanup()
        apiAhead = true
        board.holder("api")!!.refresh()
        board.confirmCleanup()
        assertEquals(EnglishStrings.groupKeptWhole("api isn't merged"), keptReason(board))

        apiStatusFails = true
        board.holder("api")!!.refresh()
        assertNull(runBlocking { listOf(board.holder("api")!!).cleanUp(CleanupOptions(), setOf(apiTask)) })
        assertEquals(EnglishStrings.groupKeptWhole("api's status is unavailable"), keptReason(board))
        assertEquals(emptyList(), removed)
    }

    @Test
    fun `an agent that starts while the rest of the group is removed keeps its worktree and says so`() {
        val board = openedGroupCleanup()
        onRemove = { board.holder("web")!!.applyDetection(AgentDetection.of(mapOf(webTask to claude))) }

        board.confirmCleanup()

        assertEquals(listOf(apiTask), removed)
        assertEquals(EnglishStrings.groupKeptPartly("claude running in web"), board.holder("web")!!.cleanupAgents.keptGroup?.describe(EnglishStrings))
    }

    @Test
    fun `a worktree locked after the dialog opens keeps the whole group`() {
        val board = openedGroupCleanup()
        api.locked = setOf(apiTask)
        board.holder("api")!!.refresh()

        board.confirmCleanup()

        assertEquals(emptyList(), removed)
        assertEquals(EnglishStrings.groupKeptWhole("api · Locked"), keptReason(board))
    }

    @Test
    fun `the next cleanup clears the notice of the kept group`() {
        val board = openedGroupCleanup()
        apiDetection = AgentDetection.of(mapOf(apiTask to claude))
        board.confirmCleanup()
        apiDetection = AgentDetection.NONE
        board.holder("api")!!.applyDetection(AgentDetection.NONE)

        board.openGroupCleanup(board.changeView.groups.single())
        board.confirmCleanup()

        assertEquals(setOf(apiTask, webTask), removed.toSet())
        assertNull(board.holder("api")!!.cleanupAgents.keptGroup)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `the multirepo view says why nothing was removed until it is dismissed`() = runComposeUiTest {
        val board = openedGroupCleanup()
        val holder = board.holder("api")!!
        apiDetection = AgentDetection.of(mapOf(apiTask to claude))
        setContent {
            val messages = rememberAppMessages()
            CompositionLocalProvider(LocalAppMessages provides messages) {
                MaterialTheme {
                    Box(Modifier.size(1000.dp, 700.dp)) {
                        WorktreeScreen(board, onOpenProjectSettings = {}, onSeeAll = {}, onOpenMachine = {}, onOpenGroup = {})
                    }
                }
            }
        }

        runOnIdle { board.confirmCleanup() }

        val notice = EnglishStrings.groupKeptWhole("claude running in api")
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText(notice).fetchSemanticsNodes().isNotEmpty() }
        runOnIdle { holder.cleanupAgents.dismissKeptGroup() }
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText(notice).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `a repository without a branch or a main worktree is named by the worktree's folder`() {
        val holder = groupBoard().holder("api")!!
        api.worktrees = listOf(apiTask to "")
        api.showsMain = false
        apiStatus = " M notes.txt\n"
        holder.refresh()

        assertNull(runBlocking { listOf(holder).cleanUp(CleanupOptions(), setOf(apiTask)) })

        assertTrue(holder.cleanupAgents.keptGroup?.describe(EnglishStrings).orEmpty().contains("api-TASK-1"))
    }

    @Test
    fun `a group is judged by what is known of its worktrees before their agents are read`() {
        val board = groupBoard()
        assertNull(board.groupCleanupBlocker(board.changeView.groups.single()))
        apiStatus = " M notes.txt\n"
        board.holder("api")!!.refresh()

        assertNotNull(board.groupCleanupBlocker(board.changeView.groups.single()))
    }

    @Test
    fun `expanded sessions forget the worktrees that are gone once every list has been read`() {
        val board = groupBoard()
        board.toggleSessions(apiTask)
        assertTrue(apiTask in board.expandedSessions)

        api.respond = { command -> if ("list" in command) failure(command, stderr = "unreadable") else respond(command, "") }
        board.holder("api")!!.refresh()
        board.toggleSessions("/gone")
        assertTrue("/gone" in board.expandedSessions)
    }

    @Test
    fun `expanded sessions are kept while a list hasn't been read`() {
        Dispatchers.setMain(StandardTestDispatcher())
        val board = uiBoard(listOf(api, web))

        board.toggleSessions("/gone")

        assertTrue("/gone" in board.expandedSessions)
    }
}
