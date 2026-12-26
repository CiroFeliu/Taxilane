package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeOrcaClient
import dev.taxilane.domain.io.OrcaClient
import dev.taxilane.domain.model.OrcaPane
import dev.taxilane.domain.model.OrcaTerminal
import dev.taxilane.domain.model.OrcaTerminalNotFound
import dev.taxilane.domain.model.OrcaWorkspace
import dev.taxilane.domain.model.WorktreeError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class FocusOrcaTerminalUseCaseTest {

    private val workspace = OrcaWorkspace.Worktree("/projects/TASK-1")
    private val orca = FakeOrcaClient(
        terminals = mapOf(workspace.path to listOf(OrcaTerminal("term_1", workspace.path, paneKey = "t1:l1"), OrcaTerminal("term_2", workspace.path, paneKey = "t2:l2"))),
    )

    private fun raising(error: Throwable): OrcaClient = object : OrcaClient by orca {
        override suspend fun bringToFront() = throw error
    }

    @Test
    fun `the second session's terminal is shown and the window raised`() = runTest {
        assertTrue(FocusOrcaTerminalUseCase(orca)(OrcaPane(workspace, "t2:l2")).isSuccess)

        assertEquals(listOf("term_2"), orca.switched)
        assertEquals(1, orca.raised)
        assertTrue(orca.created.isEmpty())
    }

    @Test
    fun `a closed terminal fails without showing another one`() = runTest {
        val result = FocusOrcaTerminalUseCase(orca)(OrcaPane(workspace, "t3:l3"))

        assertIs<OrcaTerminalNotFound>(result.exceptionOrNull())
        assertTrue(orca.switched.isEmpty())
    }

    @Test
    fun `a window that can't be raised doesn't fail the focus`() = runTest {
        assertTrue(FocusOrcaTerminalUseCase(raising(WorktreeError.OrcaNotStarted))(OrcaPane(workspace, "t1:l1")).isSuccess)
        assertEquals(listOf("term_1"), orca.switched)
    }

    @Test
    fun `a cancelled focus stays cancelled`() = runTest {
        assertFailsWith<CancellationException> { FocusOrcaTerminalUseCase(raising(CancellationException("stop")))(OrcaPane(workspace, "t1:l1")) }
    }
}
