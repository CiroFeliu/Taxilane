package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeComposeProjectRegistry
import dev.taxilane.domain.FakeComposeProjectSource
import dev.taxilane.domain.io.ComposeProjectRegistry
import dev.taxilane.domain.io.ComposeRegistryEntry
import dev.taxilane.domain.model.ComposeKeptReason
import dev.taxilane.domain.model.ComposeProject
import dev.taxilane.domain.model.ComposeResource
import dev.taxilane.domain.model.ComposeResourceKind
import dev.taxilane.domain.model.KeptComposeProject
import dev.taxilane.domain.model.ProjectConfig
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import kotlin.io.path.createDirectories
import kotlin.test.Test
import kotlin.test.assertEquals

class SharedComposeProjectTeardownTest {

    private val work = "/home/dev/work/api"
    private val personal = "/home/dev/personal/api"
    private val workTask = "/home/dev/work/worktrees/TASK-1"
    private val otherTask = "/home/dev/work/worktrees/TASK-2"
    private val personalTask = "/home/dev/personal/worktrees/TASK-1"
    private val config = ProjectConfig(baseRepositoryPath = work, worktreesRoot = "/home/dev/work/worktrees", secretFiles = emptyList())
    private val keptForWorktree = listOf(KeptComposeProject("shared-stack", ComposeKeptReason.ANOTHER_WORKTREE))

    private fun running(name: String, worktree: String) = ComposeProject(name, "running(1)", listOf("$worktree/docker-compose.yml"))

    private fun sharedStack(vararg worktrees: String) = FakeComposeProjectRegistry().also { registry ->
        worktrees.forEach { registry.record(work, ComposeRegistryEntry("shared-stack", it)) }
    }

    private fun teardown(source: FakeComposeProjectSource, registry: ComposeProjectRegistry?, remaining: suspend () -> List<String>) =
        WorktreeComposeTeardown(config, source, registry, remaining)

    @Test
    fun `removing a worktree keeps the Compose project another repository runs under the same name`() = runTest {
        val shared = worktreeComposeProjectName(work, workTask)
        assertEquals(shared, worktreeComposeProjectName(personal, personalTask))
        val volume = ComposeResource(ComposeResourceKind.VOLUME, "v1", "${shared}_data", shared)
        val source = FakeComposeProjectSource(projects = listOf(running(shared, personalTask)), resources = listOf(volume))
        val registry = FakeComposeProjectRegistry(mapOf(personal to listOf(ComposeRegistryEntry(shared, personalTask))))
        registry.record(work, ComposeRegistryEntry(shared, workTask))

        val result = teardown(source, registry) { listOf(work) }(listOf(workTask), removeVolumes = true)

        assertEquals(emptyList(), source.downs)
        assertEquals(emptyList(), source.removals)
        assertEquals(listOf(KeptComposeProject(shared, ComposeKeptReason.ANOTHER_REPOSITORY)), result?.down?.kept)
        assertEquals(emptyList(), registry.entries(work))
        assertEquals(setOf(shared), registry.recordedElsewhere(work))
    }

    @Test
    fun `removing a worktree keeps the fixed Compose project another worktree of the repository still uses`() = runTest {
        val source = FakeComposeProjectSource(projects = listOf(running("shared-stack", otherTask)))
        val registry = sharedStack(otherTask, workTask)

        val result = teardown(source, registry) { listOf(work, otherTask) }(listOf(workTask), removeVolumes = false)

        assertEquals(emptyList(), source.downs)
        assertEquals(keptForWorktree, result?.down?.kept)
        assertEquals(listOf(ComposeRegistryEntry("shared-stack", otherTask)), registry.entries(work))
    }

    @Test
    fun `the fixed Compose project is taken down with the last worktree that uses it`() = runTest {
        val source = FakeComposeProjectSource(projects = listOf(running("shared-stack", otherTask)))
        val registry = sharedStack(otherTask, workTask)

        teardown(source, registry) { listOf(work, otherTask) }(listOf(workTask), removeVolumes = false)
        val last = teardown(source, registry) { listOf(work) }(listOf(otherTask), removeVolumes = false)

        assertEquals(listOf("shared-stack" to false), source.downs)
        assertEquals(emptyList(), last?.down?.kept)
    }

    @Test
    fun `a recorded worktree that no longer exists doesn't keep the project`() = runTest {
        val source = FakeComposeProjectSource(projects = listOf(running("shared-stack", otherTask)))

        teardown(source, sharedStack(otherTask, workTask)) { listOf(work, workTask) }(listOf(workTask), removeVolumes = false)

        assertEquals(listOf("shared-stack" to false), source.downs)
    }

    @Test
    fun `every other recorded worktree counts as existing when the worktrees can't be listed`() = runTest {
        val source = FakeComposeProjectSource(projects = listOf(running("shared-stack", otherTask)))

        val result = teardown(source, sharedStack(otherTask, workTask)) { error("not a repository") }(listOf(workTask), removeVolumes = false)

        assertEquals(emptyList(), source.downs)
        assertEquals(keptForWorktree, result?.down?.kept)
    }

    @Test
    fun `a project named after another existing worktree is kept`() = runTest {
        val named = worktreeComposeProjectName(work, otherTask)
        val source = FakeComposeProjectSource(projects = listOf(running(named, otherTask)))
        val registry = FakeComposeProjectRegistry(mapOf(work to listOf(ComposeRegistryEntry(named, workTask))))

        val result = teardown(source, registry) { listOf(otherTask) }(listOf(workTask), removeVolumes = false)

        assertEquals(emptyList(), source.downs)
        assertEquals(listOf(KeptComposeProject(named, ComposeKeptReason.ANOTHER_WORKTREE)), result?.down?.kept)
    }

    @Test
    fun `a kept project is reported only when Docker knows it or one of its resources`() = runTest {
        val volume = ComposeResource(ComposeResourceKind.VOLUME, "v1", "shared-stack_data", "shared-stack")
        val unknown = FakeComposeProjectSource()
        val leftover = FakeComposeProjectSource(resources = listOf(volume))

        val neverStarted = teardown(unknown, sharedStack(otherTask, workTask)) { listOf(otherTask) }(listOf(workTask), removeVolumes = true)
        val stopped = teardown(leftover, sharedStack(otherTask, workTask)) { listOf(otherTask) }(listOf(workTask), removeVolumes = true)

        assertEquals(emptyList(), neverStarted?.down?.kept)
        assertEquals(keptForWorktree, stopped?.down?.kept)
        assertEquals(emptyList(), leftover.removals)
    }

    @Test
    fun `a registry that can't be read or written doesn't stop the teardown`() = runTest {
        val shared = worktreeComposeProjectName(work, workTask)
        val source = FakeComposeProjectSource(projects = listOf(running(shared, workTask)))
        val unreadable = object : ComposeProjectRegistry by FakeComposeProjectRegistry() {
            override fun recordedElsewhere(repositoryPath: String): Set<String> = error("unreadable")
        }
        val kept = FakeComposeProjectSource(projects = listOf(running("shared-stack", otherTask)))
        val readOnly = sharedStack(otherTask, workTask).also { it.failing = true }

        teardown(source, unreadable) { listOf(work) }(listOf(workTask), removeVolumes = false)
        val result = teardown(kept, readOnly) { listOf(otherTask) }(listOf(workTask), removeVolumes = false)

        assertEquals(listOf(shared to false), source.downs)
        assertEquals(keptForWorktree, result?.down?.kept)
        assertEquals(emptyList(), kept.downs)
    }

    @Test
    fun `the removed worktree's use of a kept project is forgotten when Docker isn't available`() = runTest {
        val registry = sharedStack(otherTask, workTask)

        val result = teardown(FakeComposeProjectSource(unavailable = "daemon stopped"), registry) { listOf(otherTask) }(listOf(workTask), removeVolumes = false)

        assertEquals("daemon stopped", result?.unavailable)
        assertEquals(listOf(ComposeRegistryEntry("shared-stack", otherTask)), registry.entries(work))
    }

    @Test
    fun `a project started from another worktree is kept when the registry only knows the removed one`() = runTest {
        val volume = ComposeResource(ComposeResourceKind.VOLUME, "v1", "shared-stack_data", "shared-stack")
        val source = FakeComposeProjectSource(projects = listOf(running("shared-stack", otherTask)), resources = listOf(volume))

        val result = teardown(source, sharedStack(workTask)) { listOf(work, otherTask, workTask) }(listOf(workTask), removeVolumes = true)

        assertEquals(emptyList(), source.downs)
        assertEquals(emptyList(), source.removals)
        assertEquals(keptForWorktree, result?.down?.kept)
    }

    @Test
    fun `a project started from the removed worktree is taken down, also when the worktree is inside the main checkout`() = runTest {
        val nested = "$work/.claude/worktrees/spike"
        val outside = FakeComposeProjectSource(projects = listOf(ComposeProject("shared-stack", "running(1)", listOf("/srv/stacks/docker-compose.yml"))))
        val inside = FakeComposeProjectSource(projects = listOf(running("shared-stack", nested)))

        teardown(outside, sharedStack(workTask)) { listOf(work) }(listOf(workTask), removeVolumes = false)
        teardown(inside, sharedStack(nested)) { listOf(work) }(listOf(nested), removeVolumes = false)

        assertEquals(listOf("shared-stack" to false), outside.downs)
        assertEquals(listOf("shared-stack" to false), inside.downs)
    }

    @Test
    fun `a worktree recorded through a link is the one Git lists by its real path`() = runTest {
        val root = Files.createTempDirectory("shared-compose")
        val real = root.resolve("real").resolve("TASK-2").createDirectories()
        val link = Files.createSymbolicLink(root.resolve("link"), root.resolve("real"))
        val source = FakeComposeProjectSource(projects = listOf(ComposeProject("shared-stack", "running(1)", emptyList())))

        teardown(source, sharedStack("$link/TASK-2", workTask)) { listOf(real.toString()) }(listOf(workTask), removeVolumes = false)

        assertEquals(emptyList(), source.downs)
    }
}
