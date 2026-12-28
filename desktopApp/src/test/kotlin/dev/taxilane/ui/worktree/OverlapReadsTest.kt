package dev.taxilane.ui.worktree

import dev.taxilane.domain.FakeShellPreferenceRepository
import dev.taxilane.domain.model.BranchType
import dev.taxilane.domain.model.MergeForecast
import dev.taxilane.domain.usecase.AgentDetection
import dev.taxilane.ui.WindowActivity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class OverlapReadsTest {

    private val dispatcher = StandardTestDispatcher()
    private val start = Instant.parse("2026-10-19T10:00:00Z")
    private val api = FakeWorktreeRepository("api", listOf("/home/dev/projects/api-TASK-1" to "feature/TASK-1"))
    private val web = FakeWorktreeRepository("web", listOf("/home/dev/projects/web-TASK-1" to "feature/TASK-1"))
    private val reads = mutableListOf<Pair<String, Long>>()
    private var gate: CompletableDeferred<Unit>? = null
    private var detections = 0
    private val events = mutableListOf<String>()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun elapsedSeconds(): Long = dispatcher.scheduler.currentTime / 1000

    private fun watchedBoard(vararg repositories: FakeWorktreeRepository) = WorktreeBoard(
        useCasesFor = { config ->
            val repository = repositories.first { it.base == config.baseRepositoryPath }
            repository.useCases(dispatcher).copy(
                resolveStartPoint = { awaitCancellation() },
                readOverlap = {
                    reads += repository.id to elapsedSeconds()
                    try {
                        gate?.await()
                    } finally {
                        events += "read ended"
                    }
                    Result.success(overlapOf("a.kt", MergeForecast.Conflict))
                },
            )
        },
        detectAgents = {
            detections++
            AgentDetection.of(emptyMap())
        },
        preferences = FakeShellPreferenceRepository(),
        clock = { start.plusMillis(dispatcher.scheduler.currentTime) },
        ioDispatcher = dispatcher,
    ).apply {
        syncCatalog(repositories.map { it.project })
        show(null)
        startWatching()
    }

    private fun boardTest(vararg repositories: FakeWorktreeRepository, body: suspend (WorktreeBoard) -> Unit) = runTest(dispatcher) {
        val board = watchedBoard(*repositories)
        try {
            body(board)
        } finally {
            board.stopWatching()
        }
    }

    private fun pass(seconds: Int) {
        dispatcher.scheduler.advanceTimeBy(seconds.seconds)
        dispatcher.scheduler.runCurrent()
    }

    @Test
    fun `overlaps are read at the first check and not again while nothing changes`() = boardTest(api) { board ->
        pass(600)

        assertEquals(listOf("api" to 3L), reads)
        assertEquals(1, board.holder("api")!!.overlaps.sharedOf(overlapTask1.path).size)
    }

    @Test
    fun `continuous changes are read once per interval and the last one isn't lost`() = boardTest(api) { board ->
        repeat(20) {
            pass(6)
            board.refreshOnFocus()
        }
        pass(120)

        assertEquals(listOf(3L, 33L, 63L, 93L, 123L), reads.map { it.second })
    }

    @Test
    fun `projects are read one at a time while agents keep being detected`() = boardTest(api, web) {
        gate = CompletableDeferred()
        pass(30)

        assertEquals(listOf("api" to 3L), reads)
        assertTrue(detections >= 9, "$detections")

        gate!!.complete(Unit)
        pass(6)
        assertEquals(listOf("api", "web"), reads.map { (project) -> project })
    }

    @Test
    fun `reloading reads them again at the next check`() = boardTest(api) { board ->
        pass(5)
        board.refreshShown()
        pass(3)

        assertEquals(listOf(3L, 6L), reads.map { it.second })
    }

    @Test
    fun `removing a worktree first ends the read that is using its folder`() {
        val removable = FakeWorktreeRepository("api", api.worktrees) { command ->
            if (command.take(3) == listOf("git", "worktree", "remove")) events += "removed"
            null
        }
        boardTest(removable) { board ->
            gate = CompletableDeferred()
            pass(3)
            val holder = board.holder("api")!!

            holder.remove(holder.worktrees.first { !it.isMain }, branchToDelete = null)
            pass(1)

            assertEquals(listOf("read ended", "removed"), events)
        }
    }

    @Test
    fun `cleaning up first ends the read in progress`() = boardTest(api) { board ->
        gate = CompletableDeferred()
        pass(3)

        board.openCleanup("api")
        board.confirmCleanup()
        pass(1)

        assertEquals(listOf("read ended"), events)
    }

    @Test
    fun `only the shown projects are read`() = boardTest(api, web) { board ->
        board.show("web")
        pass(60)

        assertEquals(listOf("web"), reads.map { (project) -> project })
    }

    @Test
    fun `a project creating a worktree isn't read`() = boardTest(api) { board ->
        pass(1)
        val holder = board.holder("api")!!
        holder.create("TASK-9", BranchType.FEATURE, startRef = "develop")
        pass(30)

        assertTrue(holder.isBusy)
        assertEquals(emptyList(), reads)
    }

    @Test
    fun `nothing is read while the window is hidden`() = boardTest(api) { board ->
        board.setWindowActivity(WindowActivity.HIDDEN)
        pass(60)
        assertEquals(emptyList(), reads)

        board.setWindowActivity(WindowActivity.FOCUSED)
        pass(3)
        assertEquals(1, reads.size)
    }
}
