package dev.taxilane

import dev.taxilane.domain.FakeComposeProjectSource
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeRepositoryTrust
import dev.taxilane.domain.model.ComposeProject
import dev.taxilane.domain.model.DockerComposeProvider
import dev.taxilane.domain.model.RepositoryProviders
import dev.taxilane.domain.model.RepositoryProvisioning
import dev.taxilane.domain.model.WorktreeComposeState
import dev.taxilane.domain.usecase.worktreeComposeProjectName
import dev.taxilane.engine.fakeEngine
import dev.taxilane.engine.fakeEnginePorts
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ComposeWiringTest {

    private val world = WiringWorld()
    private val declared = RepositoryProvisioning(providers = RepositoryProviders(dockerCompose = DockerComposeProvider()))

    @AfterTest
    fun cleanUp() = world.close()

    private fun engine(compose: FakeComposeProjectSource, provisioning: RepositoryProvisioning = declared) = fakeEngine(
        fakeEnginePorts(
            executor = world.executor,
            fileManager = world.files,
            trust = FakeRepositoryTrust(approvesEverything = true),
            provisioningSource = FakeRepositoryProvisioningSource(mapOf(world.repository to provisioning)),
            composeProjects = compose,
        ),
    )

    @Test
    fun `each worktree reads the status of its own Compose project`() = runTest {
        val name = worktreeComposeProjectName(world.repository, world.task.path)
        val engine = engine(FakeComposeProjectSource(listOf(ComposeProject(name, "running(2)", emptyList()))))

        val states = readComposeStates(engine, world.config, listOf(world.main, world.task)).getOrThrow()

        assertEquals(WorktreeComposeState(name, "running(2)"), states[world.task.path])
        assertEquals(null, states.getValue(world.repository).status)
    }

    @Test
    fun `a worktree whose environment names no project gets the name of its folder`() = runTest {
        val engine = engine(FakeComposeProjectSource(), RepositoryProvisioning())

        assertEquals(worktreeComposeProjectName(world.repository, world.task.path), composeProjectNameOf(engine, world.config, world.task.path))
        assertEquals(worktreeComposeProjectName(world.repository, "/elsewhere/gone"), composeProjectNameOf(engine, world.config, "/elsewhere/gone"))
    }

    @Test
    fun `Docker not answering is a failure`() = runTest {
        assertTrue(readComposeStates(engine(FakeComposeProjectSource(unavailable = "no daemon")), world.config, listOf(world.task)).isFailure)
    }
}
