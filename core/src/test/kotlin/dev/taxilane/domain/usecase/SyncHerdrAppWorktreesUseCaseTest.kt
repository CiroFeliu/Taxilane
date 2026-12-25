package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeHerdrAppClient
import dev.taxilane.domain.FakeHerdrAppConfigSource
import dev.taxilane.domain.FakeHerdrAppWorktreeStore
import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.io.HerdrAppWorktreeStore
import dev.taxilane.domain.model.HerdrAppCheckout
import dev.taxilane.domain.model.HerdrAppWorktrees
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.ProvisioningState
import dev.taxilane.domain.model.TaxilaneRemoval
import dev.taxilane.domain.model.canonicalPath
import kotlinx.coroutines.test.runTest
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.time.Instant
import kotlin.io.path.createDirectories
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SyncHerdrAppWorktreesUseCaseTest {

    private val root = "/home/dev/.herdr/worktrees"
    private val repository = "/home/dev/projects/main-repo"
    private val login = "$root/main-repo/feature-login"
    private val crash = "$root/main-repo/fix-crash"
    private val project = Project("p1", "main-repo", ProjectConfig(repository, "/home/dev/projects/main-repo-worktrees", emptyList()))
    private val now = Instant.parse("2026-12-10T12:00:00Z")

    private val files = InMemoryFileManager()
    private val store = FakeHerdrAppWorktreeStore()
    private val config = FakeHerdrAppConfigSource(root)
    private val actions = FakeActions()

    private fun sync(installed: Boolean = true) =
        SyncHerdrAppWorktreesUseCase(FakeHerdrAppClient(installed = installed), config, store, files, actions)

    private fun checkout(path: String) {
        files.createDirectory(path)
        files.writeText("$path/.git", "gitdir: $repository/.git/worktrees/x\n")
    }

    private fun known(vararg checkouts: HerdrAppCheckout, pending: List<String> = emptyList(), removed: List<TaxilaneRemoval> = emptyList()) {
        files.createDirectory(root)
        store.state = HerdrAppWorktrees(root, checkouts.toList(), pending, removed)
    }

    private fun recorded(path: String, branch: String? = "feature/login", repository: String? = this.repository) =
        HerdrAppCheckout(path, branch, repository)

    @Test
    fun `nothing is read or written when the Herdr app isn't installed or has no folder`() = runTest {
        checkout(login)

        assertEquals(HerdrAppSync(), sync(installed = false)().getOrThrow())
        config.root = null
        assertEquals(HerdrAppSync(), sync()().getOrThrow())
        assertEquals(HerdrAppWorktrees.EMPTY, store.state)
    }

    @Test
    fun `the first check records what is already there without provisioning it`() = runTest {
        checkout(login)

        val result = sync()().getOrThrow()

        assertEquals(HerdrAppSync(), result)
        assertEquals(HerdrAppWorktrees(root, listOf(recorded(login)), emptyList(), emptyList()), store.state)
        assertTrue(actions.provisioned.isEmpty())
    }

    @Test
    fun `a moved folder is recorded again without acting on it`() = runTest {
        known(recorded("/elsewhere/main-repo/old"))
        store.state = store.state.copy(folder = "/elsewhere", pending = listOf("/elsewhere/x"))
        checkout(login)

        sync()().getOrThrow()

        assertEquals(HerdrAppWorktrees(root, listOf(recorded(login)), emptyList(), emptyList()), store.state)
        assertTrue(actions.deleted.isEmpty())
    }

    @Test
    fun `a new checkout is provisioned on the check after the one that first saw it`() = runTest {
        known()
        checkout(login)

        val first = sync()().getOrThrow()

        assertTrue(first.provisioned.isEmpty())
        assertEquals(listOf(login), store.state.pending)

        val second = sync()().getOrThrow()

        assertEquals(listOf(login), second.provisioned)
        assertTrue(second.changed)
        assertEquals(listOf(project to login), actions.provisioned)
        assertEquals(listOf(recorded(login)), store.state.checkouts)
        assertTrue(store.state.pending.isEmpty())
    }

    @Test
    fun `a checkout Taxilane already provisioned isn't provisioned again`() = runTest {
        known(pending = listOf(login))
        checkout(login)
        actions.states[login] = ProvisioningState.DONE

        val result = sync()().getOrThrow()

        assertTrue(result.provisioned.isEmpty())
        assertFalse(result.changed)
        assertEquals(listOf(recorded(login)), store.state.checkouts)
    }

    @Test
    fun `a checkout of a repository without a project is recorded and left alone`() = runTest {
        known(pending = listOf(login))
        checkout(login)
        actions.repositories[login] = "/home/dev/other"

        sync()().getOrThrow()
        sync()().getOrThrow()

        assertTrue(actions.provisioned.isEmpty())
        assertEquals(listOf(recorded(login, repository = "/home/dev/other")), store.state.checkouts)
    }

    @Test
    fun `a checkout whose repository can't be read is recorded and left alone`() = runTest {
        known(pending = listOf(login))
        checkout(login)
        actions.repositories[login] = null

        sync()().getOrThrow()

        assertTrue(actions.provisioned.isEmpty())
        assertEquals(listOf(recorded(login, repository = null)), store.state.checkouts)
    }

    @Test
    fun `a failed provisioning is reported and not retried`() = runTest {
        known(pending = listOf(login))
        checkout(login)
        actions.provisionFailure = IOException("disk full")

        val result = sync()().getOrThrow()
        sync()().getOrThrow()

        assertEquals(listOf(login), result.failures.map { it.path })
        assertEquals("disk full", result.failures.single().error.message)
        assertEquals(1, actions.provisioned.size)
    }

    @Test
    fun `the merged branch of a checkout the app removed is deleted`() = runTest {
        known(recorded(login))

        val result = sync()().getOrThrow()

        assertEquals(listOf(project to "feature/login"), actions.deleted)
        assertEquals(listOf(HerdrAppBranchOutcome(recorded(login), BranchDeletion.Deleted)), result.branches)
        assertTrue(result.changed)
        assertTrue(store.state.checkouts.isEmpty())
    }

    @Test
    fun `an unmerged or already deleted branch is reported as such`() = runTest {
        known(recorded(login), recorded(crash, branch = "fix/crash"))
        actions.deletions["feature/login"] = BranchDeletion.KeptNotMerged
        actions.deletions["fix/crash"] = null

        val result = sync()().getOrThrow()

        assertEquals(listOf(HerdrAppBranchOutcome(recorded(login), BranchDeletion.KeptNotMerged)), result.branches)
        assertFalse(result.changed)
    }

    @Test
    fun `a checkout Taxilane removed keeps its branch and its record is used up`() = runTest {
        val listed = TaxilaneRemoval(crash, now.toEpochMilli())
        val unmatched = TaxilaneRemoval("$root/main-repo/never-seen", now.toEpochMilli())
        known(recorded(login), recorded(crash, branch = "fix/crash"), removed = listOf(TaxilaneRemoval("$login/", now.toEpochMilli()), listed, unmatched))
        checkout(crash)

        val result = sync()().getOrThrow()

        assertTrue(actions.deleted.isEmpty())
        assertTrue(result.branches.isEmpty())
        assertEquals(listOf(listed), store.state.removedByTaxilane)
    }

    @Test
    fun `with the setting off a checkout the app removed is forgotten and no branch is deleted`() = runTest {
        known(recorded(login), recorded(crash, branch = "fix/crash"), removed = listOf(TaxilaneRemoval(crash, now.toEpochMilli())))
        actions.deletesBranches = false

        val result = sync()().getOrThrow()

        assertTrue(actions.deleted.isEmpty())
        assertTrue(result.branches.isEmpty())
        assertFalse(result.changed)
        assertTrue(store.state.checkouts.isEmpty())
        assertTrue(store.state.removedByTaxilane.isEmpty())
    }

    @Test
    fun `a branch kept by a removal from Taxilane days before the check is kept`() = runTest {
        known(recorded(login))
        recordTaxilaneRemoval(store, login, now.minus(Duration.ofDays(3)))
        recordTaxilaneRemoval(store, crash, now.minus(Duration.ofHours(1)))

        val result = sync()().getOrThrow()

        assertTrue(actions.deleted.isEmpty())
        assertTrue(result.branches.isEmpty())
    }

    @Test
    fun `a branch kept by a removal from Taxilane through a symlinked folder is kept`() = runTest {
        val temporary = Files.createTempDirectory("herdr-app-worktrees")
        try {
            val real = temporary.resolve("real").createDirectories().toRealPath().toString()
            val link = Files.createSymbolicLink(temporary.resolve("link"), Path.of(real)).toString()
            config.root = link
            files.createDirectory(real)
            store.state = HerdrAppWorktrees(real, listOf(recorded("$real/main-repo/feature-login")), emptyList(), emptyList())
            recordTaxilaneRemoval(store, "$link/main-repo/feature-login", now)

            sync()().getOrThrow()

            assertTrue(actions.deleted.isEmpty())
        } finally {
            temporary.toFile().deleteRecursively()
        }
    }

    @Test
    fun `the checkouts of a repository folder that can't be listed don't count as removed`() = runTest {
        known(recorded(login))
        files.createDirectory("$root/main-repo")
        files.unreadable += "$root/main-repo"

        val result = sync()().getOrThrow()

        assertTrue(actions.deleted.isEmpty())
        assertTrue(result.branches.isEmpty())
        assertEquals(listOf(recorded(login)), store.state.checkouts)
    }

    @Test
    fun `a detached checkout or one without a project keeps every branch`() = runTest {
        known(recorded(login, branch = null), recorded(crash, branch = "fix/crash", repository = "/home/dev/other"))

        sync()().getOrThrow()

        assertTrue(actions.deleted.isEmpty())
    }

    @Test
    fun `a failed branch deletion is reported`() = runTest {
        known(recorded(login))
        actions.deleteFailure = IOException("locked")

        val result = sync()().getOrThrow()

        assertEquals(listOf(login), result.failures.map { it.path })
        assertTrue(result.branches.isEmpty())
    }

    @Test
    fun `only linked worktrees two levels down count as checkouts`() = runTest {
        files.createDirectory("$root/main-repo/clone/.git")
        files.createDirectory("$root/main-repo/plain")
        files.writeText("$root/notes.txt", "x")
        checkout(login)

        sync()().getOrThrow()

        assertEquals(listOf(login), store.state.checkouts.map { it.path })
    }

    @Test
    fun `a failed read of the state fails the check`() = runTest {
        known()
        val failing = SyncHerdrAppWorktreesUseCase(FakeHerdrAppClient(), config, ThrowingStore, files, actions)

        assertTrue(failing().isFailure)
    }

    @Test
    fun `an unreadable folder changes nothing`() = runTest {
        store.state = HerdrAppWorktrees(root, listOf(recorded(login)), emptyList(), emptyList())

        val result = sync()().getOrThrow()

        assertEquals(HerdrAppSync(), result)
        assertEquals(listOf(recorded(login)), store.state.checkouts)
        assertTrue(actions.deleted.isEmpty())
    }

    @Test
    fun `a checkout Git can't describe is reported and tried again`() = runTest {
        known(pending = listOf(login))
        checkout(login)
        actions.describeFailure = IOException("no such directory")

        val result = sync()().getOrThrow()

        assertEquals(listOf(login), result.failures.map { it.path })
        assertEquals(listOf(login), store.state.pending)
        assertTrue(store.state.checkouts.isEmpty())
    }

    @Test
    fun `a marker or a branch check that throws is reported without stopping the others`() = runTest {
        known(recorded(crash, branch = "fix/crash"), pending = listOf(login))
        checkout(login)
        actions.markerFailure = IOException("unreadable .git")
        actions.deleteThrows = IOException("repository moved")

        val result = sync()().getOrThrow()

        assertEquals(setOf(login, crash), result.failures.map { it.path }.toSet())
        assertEquals(listOf(recorded(login)), store.state.checkouts)
    }

    @Test
    fun `a checkout Git is still writing waits for the next check`() = runTest {
        known(pending = listOf(login))
        checkout(login)
        files.writeText("$repository/.git/worktrees/x/locked", "initializing")

        sync()().getOrThrow()

        assertTrue(actions.provisioned.isEmpty())
        assertEquals(listOf(login), store.state.pending)

        files.deleteFile("$repository/.git/worktrees/x/locked")
        sync()().getOrThrow()

        assertEquals(listOf(project to login), actions.provisioned)
    }

    @Test
    fun `a checkout locked by its user or with a relative gitdir is provisioned`() = runTest {
        known(pending = listOf(login, crash))
        checkout(login)
        files.writeText("$repository/.git/worktrees/x/locked", "on a USB drive")
        files.createDirectory(crash)
        files.writeText("$crash/.git", "gitdir: ../../../projects/main-repo/.git/worktrees/y\n")
        files.writeText("$crash/../../../projects/main-repo/.git/worktrees/y/locked", "initializing")

        sync()().getOrThrow()

        assertEquals(listOf(login), actions.provisioned.map { it.second })
    }

    @Test
    fun `a file in the folder and an unreadable git file are no obstacle`() = runTest {
        known(pending = listOf(login))
        files.writeText("$root/notes.txt", "")
        checkout(login)
        files.unreadable += "$login/.git"

        sync()().getOrThrow()

        assertEquals(listOf(login), actions.provisioned.map { it.second })
    }

    @Test
    fun `a git file without gitdir doesn't count as being written`() = runTest {
        known(pending = listOf(login))
        files.createDirectory(login)
        files.writeText("$login/.git", "something else\n")

        sync()().getOrThrow()

        assertEquals(listOf(login), actions.provisioned.map { it.second })
    }

    @Test
    fun `a removal by Taxilane is recorded once by its canonical path and kept`() {
        val old = TaxilaneRemoval(canonicalPath(crash), now.minus(Duration.ofDays(30)).toEpochMilli())
        store.state = HerdrAppWorktrees(root, listOf(recorded(login), recorded(crash)), emptyList(), listOf(old))

        recordTaxilaneRemoval(store, "$login/", now)
        recordTaxilaneRemoval(store, login, now)

        assertEquals(listOf(old, TaxilaneRemoval(canonicalPath(login), now.toEpochMilli())), store.state.removedByTaxilane)
    }

    @Test
    fun `a removal of a checkout the watch doesn't track yet is recorded`() {
        known(pending = listOf(login))

        recordTaxilaneRemoval(store, login, now)
        recordTaxilaneRemoval(store, crash, now)

        assertEquals(listOf(login, crash).map(::canonicalPath), store.state.removedByTaxilane.map { it.path })
    }

    @Test
    fun `a checkout another process is provisioning waits until that ends`() = runTest {
        known(pending = listOf(login))
        checkout(login)
        actions.states[login] = ProvisioningState.IN_PROGRESS

        sync()().getOrThrow()

        assertTrue(actions.provisioned.isEmpty())
        assertEquals(listOf(login), store.state.pending)
        assertTrue(store.state.checkouts.isEmpty())

        actions.states[login] = ProvisioningState.NONE
        sync()().getOrThrow()

        assertEquals(listOf(project to login), actions.provisioned)
    }

    @Test
    fun `a checkout another process starts provisioning during the check waits for a later one`() = runTest {
        known(pending = listOf(login, crash))
        checkout(login)
        checkout(crash)
        actions.whileProvisioning = { actions.states[crash] = ProvisioningState.IN_PROGRESS }

        sync()().getOrThrow()

        assertEquals(listOf(project to login), actions.provisioned)
        assertEquals(listOf(login), store.state.checkouts.map { it.path })
        assertEquals(listOf(crash), store.state.pending)
    }

    @Test
    fun `a checkout Taxilane removes while the check provisions it keeps its branch`() = runTest {
        known(pending = listOf(login))
        checkout(login)
        actions.whileProvisioning = {
            recordTaxilaneRemoval(store, login, now)
            files.deleteRecursively(login)
        }

        sync()().getOrThrow()
        val next = sync()().getOrThrow()

        assertTrue(actions.deleted.isEmpty())
        assertTrue(next.branches.isEmpty())
        assertTrue(store.state.checkouts.isEmpty())
        assertTrue(store.state.removedByTaxilane.isEmpty())
    }

    @Test
    fun `a removal outside the watched folder isn't recorded`() {
        recordTaxilaneRemoval(store, login, now)

        assertEquals(HerdrAppWorktrees.EMPTY, store.state)

        store.state = HerdrAppWorktrees(root, listOf(recorded(login)), listOf(crash), emptyList())
        recordTaxilaneRemoval(store, "/home/dev/projects/main-repo-worktrees/TASK-1", now)

        assertTrue(store.state.removedByTaxilane.isEmpty())
    }

    private object ThrowingStore : HerdrAppWorktreeStore {
        override fun read(): HerdrAppWorktrees = throw IOException("unreadable")

        override fun update(transform: (HerdrAppWorktrees) -> HerdrAppWorktrees) = Unit
    }

    private inner class FakeActions : HerdrAppWorktreeActions {
        val provisioned = mutableListOf<Pair<Project, String>>()
        val deleted = mutableListOf<Pair<Project, String>>()
        val states = mutableMapOf<String, ProvisioningState>()
        val repositories = mutableMapOf<String, String?>()
        val deletions = mutableMapOf<String, BranchDeletion?>()
        var provisionFailure: Throwable? = null
        var deleteFailure: Throwable? = null
        var describeFailure: Throwable? = null
        var markerFailure: Throwable? = null
        var deleteThrows: Throwable? = null
        var deletesBranches = true
        var whileProvisioning: () -> Unit = {}

        override fun projects(): List<Project> = listOf(project)

        override fun deletesMergedBranches(): Boolean = deletesBranches

        override fun provisioningState(path: String): ProvisioningState {
            markerFailure?.let { throw it }
            return states[path] ?: ProvisioningState.NONE
        }

        override suspend fun describe(path: String): HerdrAppCheckout = describeFailure?.let { throw it } ?: HerdrAppCheckout(
            path,
            if (path == crash) "fix/crash" else "feature/login",
            if (path in repositories) repositories[path] else repository,
        )

        override suspend fun provision(project: Project, path: String): Result<Unit> {
            provisioned += project to path
            whileProvisioning()
            return provisionFailure?.let { Result.failure(it) } ?: Result.success(Unit)
        }

        override suspend fun deleteMergedBranch(project: Project, branch: String): Result<BranchDeletion?> {
            deleted += project to branch
            deleteThrows?.let { throw it }
            deleteFailure?.let { return Result.failure(it) }
            return Result.success(if (branch in deletions) deletions[branch] else BranchDeletion.Deleted)
        }
    }
}
