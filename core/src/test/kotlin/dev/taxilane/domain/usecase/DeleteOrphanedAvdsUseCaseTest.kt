package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeAndroidSdk
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.cloneName
import dev.taxilane.domain.io.AndroidSdk
import dev.taxilane.domain.model.AvdFailure
import dev.taxilane.domain.model.AvdProblem
import dev.taxilane.domain.model.EmulatorProvider
import dev.taxilane.domain.model.EmulatorState
import dev.taxilane.domain.model.OwnedAvd
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RepositoryProviders
import dev.taxilane.domain.model.RepositoryProvisioning
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeEnvironment
import dev.taxilane.domain.model.WorktreeError
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class DeleteOrphanedAvdsUseCaseTest {

    private val repository = "/home/dev/projects/main-repo"
    private val folder = "/home/dev/projects/worktrees"
    private val gone = "$folder/TASK-1"
    private val alsoGone = "$folder/TASK-2"
    private val config = ProjectConfig(baseRepositoryPath = repository, worktreesRoot = folder, secretFiles = emptyList())
    private val sdk = FakeAndroidSdk()
    private val files = InMemoryFileManager()
    private var listed: Result<List<Worktree>> = Result.success(listOf(Worktree(repository, "develop", isMain = true)))
    private var ports: Result<Map<String, Int>> = Result.success(emptyMap())
    private var projects = listOf(config)
    private val base = "Pixel_8_API_35"
    private val goneAvd = OwnedAvd(cloneName(base, gone), gone)
    private val alsoGoneAvd = OwnedAvd(cloneName(base, alsoGone), alsoGone)

    private fun useCase(android: AndroidSdk = sdk, emulator: EmulatorProvider? = EmulatorProvider()) = DeleteOrphanedAvdsUseCase(
        FakeRepositoryProvisioningSource(byRepository = mapOf(repository to RepositoryProvisioning(providers = RepositoryProviders(emulator = emulator)))),
        android,
        files,
        EmulatorShutdown(android, pause = {}, pollIntervalMs = 1_000, exitTimeoutMs = 2_000),
        WorktreeLookup(
            worktrees = { listed },
            environment = { _, worktree -> ports.map { WorktreeEnvironment(ports = listOfNotNull(it[worktree.path]?.let { port -> "emulator" to port }).toMap()) } },
            projects = { projects },
        ),
    )

    private suspend fun copy(worktree: String, owner: String = repository) = sdk.cloneAvd(base, owner, worktree)

    private fun run(serial: String, avd: String?) {
        sdk.states[serial] = EmulatorState.RUNNING
        if (avd != null) sdk.runningAvds[serial] = avd
    }

    @Test
    fun `only the copies of this repository's worktrees that are gone are orphaned`() = runTest {
        copy(gone)
        copy("$folder/TASK-3")
        files.writeText("$folder/TASK-3/.git", "gitdir: x")
        copy("$folder/TASK-4")
        copy("$folder/TASK-5", owner = "/home/dev/projects/api")
        listed = Result.success(listOf(Worktree("$folder/TASK-4", "feature/TASK-4", isPrunable = true)))

        assertEquals(listOf(goneAvd), useCase().orphans(config).getOrThrow())
        assertEquals(emptyList(), useCase(emulator = null).orphans(config).getOrThrow())
    }

    @Test
    fun `copies without a record are looked for in the project's and Claude Code's worktrees folders`() = runTest {
        val claude = "$repository/.claude/worktrees/fix"
        sdk.clones[gone] = mutableSetOf(goneAvd.name)
        sdk.clones[claude] = mutableSetOf(cloneName(base, claude))

        assertEquals(setOf(gone, claude), useCase().orphans(config).getOrThrow().map { it.worktreePath }.toSet())
        assertEquals(listOf(claude), useCase().orphans(config.copy(worktreesRoot = "")).getOrThrow().map { it.worktreePath })
    }

    @Test
    fun `nothing is orphaned when Git can't list the worktrees`() = runTest {
        copy(gone)
        val failure = WorktreeError.RepositoryNotFound(repository)
        listed = Result.failure(failure)

        assertEquals(failure, useCase().orphans(config).exceptionOrNull())
        assertEquals(AvdDeletion(failures = listOf(failure)), useCase()(config) { true })
        assertTrue(sdk.deletedAvds.isEmpty())
    }

    @Test
    fun `without copies neither Git nor adb is asked`() = runTest {
        listed = Result.failure(IllegalStateException("not needed"))

        assertEquals(emptyList(), useCase().orphans(config).getOrThrow())
        assertEquals(AvdDeletion(), useCase()(config) { true })
        assertEquals(RunningOrphans(), useCase().running(config, emptyList()).getOrThrow())
        assertEquals(0, sdk.attachedQueries)
    }

    @Test
    fun `orphaned copies are deleted and the other emulators keep running`() = runTest {
        copy(gone)
        copy(alsoGone)
        run("emulator-5554", base)
        sdk.physical["R5CT10ABCDE"] = "device"

        assertEquals(AvdDeletion(deleted = listOf(goneAvd.name, alsoGoneAvd.name)), useCase()(config) { true })

        assertTrue(sdk.stopped.isEmpty())
    }

    @Test
    fun `the emulator running an orphaned copy is stopped before the copy is deleted`() = runTest {
        copy(gone)
        run("emulator-5554", base)
        run("emulator-5556", goneAvd.name)

        assertEquals(RunningOrphans(abandoned = mapOf("emulator-5556" to goneAvd.name)), useCase().running(config, listOf(goneAvd)).getOrThrow())
        assertEquals(AvdDeletion(deleted = listOf(goneAvd.name), stoppedEmulators = listOf("emulator-5556")), useCase()(config) { true })

        assertEquals(listOf("emulator-5556"), sdk.stopped)
    }

    @Test
    fun `an emulator that doesn't exit keeps its copy and the rest are deleted`() = runTest {
        copy(gone)
        copy(alsoGone)
        run("emulator-5556", goneAvd.name)
        sdk.stopFailure = WorktreeError.EmulatorDidNotExit("emulator-5556", 5556)

        val deletion = useCase()(config) { true }

        assertEquals(AvdDeletion(deleted = listOf(alsoGoneAvd.name), failures = listOf(sdk.stopFailure as WorktreeError)), deletion)
    }

    @Test
    fun `an emulator that doesn't say what it runs keeps every orphaned copy`() = runTest {
        copy(gone)
        run("emulator-5554", null)

        val deletion = useCase()(config) { true }

        assertEquals(AvdProblem.EmulatorUnidentified("emulator-5554"), assertIs<AvdFailure>(deletion.failures.single()).problem)
        assertTrue(useCase().running(config, listOf(goneAvd)).isFailure)
        assertTrue(sdk.stopped.isEmpty())
        assertTrue(sdk.deletedAvds.isEmpty())
    }

    @Test
    fun `without the SDK the orphaned copies are kept`() = runTest {
        copy(gone)
        sdk.missing = true

        assertIs<WorktreeError.AndroidSdkNotFound>(useCase()(config) { true }.failures.single())
        assertTrue(sdk.deletedAvds.isEmpty())
    }

    @Test
    fun `copies already handled by the removal and worktrees created again are left alone`() = runTest {
        copy(gone)
        copy(alsoGone)
        assertEquals(2, useCase().orphans(config).getOrThrow().size)
        files.writeText("$alsoGone/.git", "gitdir: x")

        assertEquals(AvdDeletion(), useCase()(config) { it.worktreePath != gone })
        assertTrue(sdk.deletedAvds.isEmpty())
    }

    @Test
    fun `an unreadable AVD folder is reported`() = runTest {
        val unreadable = object : AndroidSdk by sdk {
            override fun ownedAvds(repositoryPath: String, worktreeFolders: List<String>): List<OwnedAvd> = error("denied")
        }

        val failure = useCase(unreadable)(config) { true }.failures.single()

        assertEquals(AvdProblem.ListFailed(repository, "java.lang.IllegalStateException: denied"), assertIs<AvdFailure>(failure).problem)
    }

    @Test
    fun `a missing worktree that Git lists through another spelling of its folder keeps its copy`() = runTest {
        val real = Files.createTempDirectory("orphaned-avds").toRealPath()
        try {
            val target = Files.createDirectories(real.resolve("worktrees"))
            val link = Files.createSymbolicLink(real.resolve("link"), target)
            copy("$link/TASK-1")
            listed = Result.success(listOf(Worktree("$target/TASK-1", "feature/TASK-1", isLocked = true)))

            assertEquals(emptyList(), useCase().orphans(config).getOrThrow())
        } finally {
            real.toFile().deleteRecursively()
        }
    }

    @Test
    fun `a copy without a record in a folder shared with another project isn't orphaned`() = runTest {
        sdk.clones[gone] = mutableSetOf(goneAvd.name)
        projects = listOf(config, config.copy(baseRepositoryPath = "/home/dev/projects/api"))
        assertEquals(emptyList(), useCase().orphans(config).getOrThrow())

        projects = listOf(config, ProjectConfig("/home/dev/projects/api", "/home/dev/projects/api-worktrees", emptyList()))
        assertEquals(listOf(goneAvd), useCase().orphans(config).getOrThrow())
    }

    @Test
    fun `the copy that a moved worktree's emulator still runs is kept`() = runTest {
        copy(gone)
        copy(alsoGone)
        run("emulator-5556", goneAvd.name)
        val moved = Worktree("/home/dev/elsewhere/TASK-1", "feature/TASK-1")
        listed = Result.success(listOf(moved, Worktree("/home/dev/missing", "x", isPrunable = true)))
        ports = Result.success(mapOf(moved.path to 5556))

        val deletion = useCase()(config) { true }

        assertEquals(listOf(alsoGoneAvd.name), deletion.deleted)
        assertEquals(AvdProblem.StillInUse(goneAvd.name, "emulator-5556"), assertIs<AvdFailure>(deletion.failures.single()).problem)
        assertTrue(sdk.stopped.isEmpty())
    }

    @Test
    fun `a running copy is kept when the worktrees' ports can't be read`() = runTest {
        copy(gone)
        run("emulator-5556", goneAvd.name)
        ports = Result.failure(WorktreeError.RepositoryNotFound(repository))

        assertIs<WorktreeError.RepositoryNotFound>(useCase()(config) { true }.failures.single())
        assertTrue(sdk.stopped.isEmpty())
        assertTrue(sdk.deletedAvds.isEmpty())
    }
}
