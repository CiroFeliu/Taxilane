package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeComposeProjectRegistry
import dev.taxilane.domain.FakeComposeProjectSource
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.success
import dev.taxilane.domain.io.ComposeProjectRegistry
import dev.taxilane.domain.io.ComposeRegistryEntry
import dev.taxilane.domain.model.ComposeKeptReason
import dev.taxilane.domain.model.ComposeProject
import dev.taxilane.domain.model.ComposeResource
import dev.taxilane.domain.model.ComposeResourceKind
import dev.taxilane.domain.model.KeptComposeProject
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.Worktree
import kotlinx.coroutines.test.runTest
import org.junit.Assume.assumeTrue
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import kotlin.io.path.createDirectories
import kotlin.io.path.createFile
import kotlin.io.path.exists
import kotlin.test.Test
import kotlin.test.assertEquals

class SharedComposeProjectTeardownTest {

    private val root = Files.createTempDirectory("shared-compose").toRealPath().toString().replace('\\', '/')
    private val work = "$root/work/api"
    private val personal = "$root/personal/api"
    private val workTask = "$root/work/worktrees/TASK-1"
    private val otherTask = "$root/work/worktrees/TASK-2"
    private val personalTask = "$root/personal/worktrees/TASK-1"
    private val config = ProjectConfig(baseRepositoryPath = work, worktreesRoot = "$root/work/worktrees", secretFiles = emptyList())
    private val keptForWorktree = listOf(KeptComposeProject("shared-stack", ComposeKeptReason.ANOTHER_WORKTREE))

    private fun running(name: String, worktree: String) = ComposeProject(name, "running(1)", listOf(composeFile(worktree)))

    private fun composeFile(folder: String, name: String = "docker-compose.yml"): String =
        Path.of(folder).createDirectories().resolve(name).also { if (!it.exists()) it.createFile() }.toString()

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
            override fun release(repositoryPath: String, entries: Set<ComposeRegistryEntry>): Set<String> = error("unreadable")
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
    fun `a project kept for the worktree that started it is recorded for that worktree and isn't a leftover`() = runTest {
        val source = FakeComposeProjectSource(projects = listOf(running("shared-stack", otherTask)))
        val registry = sharedStack(workTask)
        val left = listOf(work, otherTask).map { Worktree(it, "feature/${it.substringAfterLast('/')}", isMain = it == work) }

        teardown(source, registry) { listOf(work, otherTask) }(listOf(workTask), removeVolumes = false)

        assertEquals(listOf(ComposeRegistryEntry("shared-stack", otherTask)), registry.entries(work))
        assertEquals(emptySet(), leftoverProjects(work, left, registry))
    }

    @Test
    fun `a project with a compose file in the removed worktree is taken down, also when another file is in the main checkout`() = runTest {
        val named = worktreeComposeProjectName(work, workTask)
        val files = listOf(composeFile(work, "compose.override.yml"), "$workTask/docker-compose.yml")
        val source = FakeComposeProjectSource(projects = listOf(ComposeProject(named, "running(1)", files)))

        teardown(source, FakeComposeProjectRegistry()) { listOf(work) }(listOf(workTask), removeVolumes = false)

        assertEquals(listOf(named to false), source.downs)
    }

    @Test
    fun `a project last started from a worktree that is gone is taken down with its last user inside the main checkout`() = runTest {
        val last = "$work/.claude/worktrees/t1"
        val gone = ComposeProject("shared-stack", "running(1)", listOf("$work/.claude/worktrees/t2/docker-compose.yml", "-", "not\u0000a path"))
        val source = FakeComposeProjectSource(projects = listOf(gone))
        Path.of(work).createDirectories()

        teardown(source, sharedStack(last)) { listOf(work) }(listOf(last), removeVolumes = false)

        assertEquals(listOf("shared-stack" to false), source.downs)
    }

    @Test
    fun `a project started outside the removed worktree is kept when the worktrees can't be listed`() = runTest {
        val elsewhere = FakeComposeProjectSource(projects = listOf(running("shared-stack", otherTask)))
        val here = FakeComposeProjectSource(projects = listOf(running("shared-stack", workTask)))
        val nowhere = FakeComposeProjectSource(projects = listOf(ComposeProject("shared-stack", "running(1)", listOf("$otherTask/gone.yml"))))

        val result = teardown(elsewhere, sharedStack(workTask)) { error("not a repository") }(listOf(workTask), removeVolumes = true)
        teardown(here, sharedStack(workTask)) { error("not a repository") }(listOf(workTask), removeVolumes = false)
        teardown(nowhere, sharedStack(workTask)) { error("not a repository") }(listOf(workTask), removeVolumes = false)

        assertEquals(emptyList(), elsewhere.downs)
        assertEquals(keptForWorktree, result?.down?.kept)
        assertEquals(listOf("shared-stack" to false), here.downs)
        assertEquals(listOf("shared-stack" to false), nowhere.downs)
    }

    @Test
    fun `a project kept without knowing its worktree stays recorded for the removed one`() = runTest {
        val source = FakeComposeProjectSource(projects = listOf(running("shared-stack", otherTask)))
        val registry = sharedStack(workTask)

        teardown(source, registry) { error("not a repository") }(listOf(workTask), removeVolumes = false)

        assertEquals(listOf(ComposeRegistryEntry("shared-stack", workTask)), registry.entries(work))
    }

    @Test
    fun `a project another repository records is kept when the registry can be read but not written`() = runTest {
        val shared = worktreeComposeProjectName(work, workTask)
        val source = FakeComposeProjectSource(projects = listOf(running(shared, personalTask)))
        val stored = FakeComposeProjectRegistry(mapOf(personal to listOf(ComposeRegistryEntry(shared, personalTask))))
        val locked = object : ComposeProjectRegistry by stored {
            override fun release(repositoryPath: String, entries: Set<ComposeRegistryEntry>): Set<String> = error("locked")
        }

        val result = teardown(source, locked) { listOf(work) }(listOf(workTask), removeVolumes = true)

        assertEquals(emptyList(), source.downs)
        assertEquals(listOf(KeptComposeProject(shared, ComposeKeptReason.ANOTHER_REPOSITORY)), result?.down?.kept)
    }

    @Test
    fun `a compose file that can't be reached still counts as its worktree's`() = runTest {
        assumeTrue(Path.of(root).fileSystem.supportedFileAttributeViews().contains("posix"))
        val file = composeFile(otherTask)
        val source = FakeComposeProjectSource(projects = listOf(ComposeProject("shared-stack", "running(1)", listOf(file))))
        Files.setPosixFilePermissions(Path.of(otherTask), emptySet())
        assumeTrue(!Files.exists(Path.of(file)))

        val result = runCatching { teardown(source, sharedStack(workTask)) { listOf(work, otherTask) }(listOf(workTask), removeVolumes = true) }
        Files.setPosixFilePermissions(Path.of(otherTask), PosixFilePermissions.fromString("rwx------"))

        assertEquals(keptForWorktree, result.getOrThrow()?.down?.kept)
        assertEquals(emptyList(), source.downs)
    }

    @Test
    fun `a worktree that records the project while it is taken down stays recorded`() = runTest {
        val stored = sharedStack(workTask)
        val late = ComposeRegistryEntry("shared-stack", otherTask)
        val registry = object : ComposeProjectRegistry by stored {
            override fun release(repositoryPath: String, entries: Set<ComposeRegistryEntry>): Set<String> =
                stored.release(repositoryPath, entries).also { stored.record(work, late) }
        }

        teardown(FakeComposeProjectSource(), registry) { listOf(work) }(listOf(workTask), removeVolumes = false)

        assertEquals(listOf(late), stored.entries(work))
    }

    @Test
    fun `a project recorded by a worktree whose folder was deleted is left behind, though Git still lists the worktree`() {
        Path.of(otherTask).parent.createDirectories()
        val listed = listOf(Worktree(work, "develop", isMain = true), Worktree(otherTask, "feature/TASK-2", isPrunable = true))

        assertEquals(setOf("shared-stack"), leftoverProjects(work, listed, sharedStack(otherTask)))
    }

    @Test
    fun `a compose file linked into a worktree belongs to that worktree`() = runTest {
        val target = composeFile(work)
        val link = runCatching { Files.createSymbolicLink(Path.of(otherTask).createDirectories().resolve("docker-compose.yml"), Path.of(target)) }.getOrNull()
        assumeTrue("symbolic links are not supported here", link != null)
        val source = FakeComposeProjectSource(projects = listOf(ComposeProject("shared-stack", "running(1)", listOf("$otherTask/docker-compose.yml"))))
        val registry = sharedStack(workTask)

        teardown(source, registry) { listOf(work, otherTask) }(listOf(workTask), removeVolumes = false)

        assertEquals(listOf(ComposeRegistryEntry("shared-stack", otherTask)), registry.entries(work))
    }

    @Test
    fun `a project taken down with nothing left is no longer recorded, and one that leaves a volume still is`() = runTest {
        val named = worktreeComposeProjectName(work, workTask)
        val volume = ComposeResource(ComposeResourceKind.VOLUME, "v1", "${named}_data", named)
        val clean = FakeComposeProjectRegistry(mapOf(work to listOf(ComposeRegistryEntry(named, workTask))))
        val withVolume = FakeComposeProjectRegistry(mapOf(work to listOf(ComposeRegistryEntry(named, workTask))))

        teardown(FakeComposeProjectSource(projects = listOf(running(named, workTask))), clean) { listOf(work) }(listOf(workTask), removeVolumes = false)
        teardown(FakeComposeProjectSource(projects = listOf(running(named, workTask)), resources = listOf(volume)), withVolume) { listOf(work) }(listOf(workTask), removeVolumes = false)

        assertEquals(emptyList(), clean.entries(work))
        assertEquals(listOf(ComposeRegistryEntry(named, workTask)), withVolume.entries(work))
    }

    @Test
    fun `a worktree Git still lists after its folder was deleted isn't one of the worktrees left`() = runTest {
        val porcelain = listOf(
            "worktree $work", "HEAD abc123", "branch refs/heads/develop", "",
            "worktree $otherTask", "HEAD def456", "branch refs/heads/feature/TASK-2", "prunable gitdir file points to non-existent location", "",
            "worktree $root/unmounted/TASK-3", "HEAD 789aaa", "branch refs/heads/feature/TASK-3", "prunable gitdir file points to non-existent location",
        ).joinToString("\n")
        Path.of(otherTask).parent.createDirectories()
        val executor = FakeShellCommandExecutor { success(it, stdout = porcelain) }

        assertEquals(listOf(work, "$root/unmounted/TASK-3"), worktreePathsOf(config, executor)())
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
