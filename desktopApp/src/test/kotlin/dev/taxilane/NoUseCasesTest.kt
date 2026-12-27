package dev.taxilane

import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.ComposeAction
import dev.taxilane.domain.model.EditorId
import dev.taxilane.domain.model.OrcaPane
import dev.taxilane.domain.model.OrcaWorkspace
import dev.taxilane.domain.model.TerminalId
import dev.taxilane.domain.model.Worktree
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NoUseCasesTest {

    private val worktree = Worktree("/projects/TASK-123", "feature/TASK-123")

    @Test
    fun `without simulators nothing is available and the init script does nothing`() = runTest {
        val setup = SimulatorSetup.NONE

        setup.installInitScript().getOrThrow()

        assertFalse(setup.isAvailable("/projects/app") || setup.isWired("/projects/app") || setup.usesKotlinMultiplatform("/projects/app") || setup.isInitScriptInstalled())
        assertEquals(emptyList(), setup.runtimes().getOrThrow())
        assertTrue(setup.uninstallInitScript().isSuccess)
        assertEquals("", setup.snippet + setup.initScriptPath)
    }

    @Test
    fun `without providers no device or app is declared, started or found`() = runTest {
        val emulator = EmulatorUseCases.NONE
        val simulator = SimulatorUseCases.NONE
        val app = HeadlessAppUseCases.NONE

        assertFalse(emulator.declared() || simulator.declared() || app.declared())
        assertTrue(emulator.start(worktree.path).isFailure && simulator.start(worktree.path).isFailure)
        assertNull(emulator.stop(worktree.path).getOrThrow())
        assertNull(simulator.stop(worktree.path).getOrThrow())
        assertEquals(emptyList(), emulator.stopSerials(listOf("emulator-5554")).getOrThrow())
        assertEquals(emptyList(), simulator.orphans().getOrThrow())
        assertEquals(emptyList(), simulator.delete(listOf("UDID")).getOrThrow())
        assertNull(app.read(worktree.path).getOrThrow())
        assertFalse(app.stop(worktree.path).getOrThrow().wasRunning)
    }

    @Test
    fun `without build tools nothing is listed nor run`() = runTest {
        assertNull(MavenUseCases.NONE.provider())
        assertEquals(emptyList(), MavenUseCases.NONE.listDaemons(listOf(worktree)).getOrThrow())
        assertEquals(emptyList(), MavenUseCases.NONE.stopDaemons(listOf(1L)).getOrThrow().stopped)
        assertNull(ComposeUseCases.NONE.provider())
        assertEquals(emptyMap(), ComposeUseCases.NONE.readStates(listOf(worktree)).getOrThrow())
        assertTrue(ComposeUseCases.NONE.run(worktree.path, ComposeAction.Up()).isFailure)
        assertTrue(ComposeUseCases.NONE.down(worktree.path).isSuccess)
        assertEquals(emptyList(), ProvisioningUseCases.NONE.check(worktree.path).getOrThrow())
        assertTrue(ProvisioningUseCases.NONE.provision(worktree.path).isSuccess)
    }

    @Test
    fun `without tools or runners opening a worktree fails`() = runTest {
        val tools = ToolUseCases.NONE
        val agent = AgentLaunchConfig()

        assertTrue(tools.openInTerminal(worktree.path, TerminalId.TERMINAL, agent).isFailure)
        assertTrue(tools.openInEditor(worktree.path, EditorId.VS_CODE).isFailure)
        assertTrue(tools.openFolder(worktree.path).isFailure)
        assertTrue(tools.openInClaudeDesktop(worktree.path).isFailure)
        assertTrue(OrcaUseCases.NONE.open(worktree, agent).isFailure)
        assertTrue(OrcaUseCases.NONE.focus(OrcaPane(OrcaWorkspace.Worktree(worktree.path), "t1:l1")).isFailure)
        assertTrue(HerdrUseCases.NONE.open(worktree, agent).isFailure)
        assertTrue(HerdrAppUseCases.NONE.open(worktree, agent, null).isFailure)
    }
}
