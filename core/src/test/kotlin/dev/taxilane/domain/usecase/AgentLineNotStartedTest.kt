package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeHerdrAppClient
import dev.taxilane.domain.FakeOrcaClient
import dev.taxilane.domain.model.EnvironmentCommand
import dev.taxilane.domain.model.HerdrAppError
import dev.taxilane.domain.model.OrcaWorkspace
import dev.taxilane.domain.model.WorktreeError
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AgentLineNotStartedTest {

    private val folder = "/home/dev/projects/worktrees/TASK-8"
    private val variables = listOf("API_TOKEN" to "made-up-token-value-1234", "QUOTED" to "it's made-up")
    private val shown = mapOf(
        false to "env 'API_TOKEN=<hidden>' 'QUOTED=<hidden>' claude -n main-repo-task-8",
        true to "\$env:API_TOKEN = '<hidden>'; \$env:QUOTED = '<hidden>'; claude -n main-repo-task-8",
    )

    @Test
    fun `an agent that doesn't start in Orca is reported without the environment's values`() = runTest {
        shown.forEach { (usesPowerShell, line) ->
            val orca = FakeOrcaClient(startsAgents = false)

            val error = assertFailsWith<WorktreeError.OrcaAgentNotStarted> {
                orcaLauncher(orca).start(OrcaWorkspace.Worktree(folder), folder, "claude", "Claude", "main-repo-task-8") {
                    EnvironmentCommand.launchLine(variables, it, usesPowerShell)
                }
            }

            assertTrue("made-up-token-value-1234" in orca.created.single().command)
            assertEquals(line, error.command)
            assertTrue(line in error.message)
            assertFalse("made-up" in error.command + error.message)
        }
    }

    @Test
    fun `an agent that doesn't start in the Herdr app is reported without the environment's values`() = runTest {
        shown.forEach { (usesPowerShell, line) ->
            listOf(null, "sp1").forEach { space ->
                val app = FakeHerdrAppClient(startsAgents = false)

                val error = assertFailsWith<HerdrAppError.AgentNotStarted> {
                    herdrAppLauncher(app, usesPowerShell = usesPowerShell).start(folder, space, "TASK-8", "claude", "Claude", "main-repo-task-8", variables)
                }

                assertTrue("made-up-token-value-1234" in app.launched.single().argv.last())
                assertEquals(line, error.command)
                assertTrue(line in error.message)
                assertFalse("made-up" in error.command + error.message)
            }
        }
    }
}
