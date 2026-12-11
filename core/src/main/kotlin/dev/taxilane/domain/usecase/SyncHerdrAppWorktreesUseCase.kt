package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.HerdrAppClient
import dev.taxilane.domain.io.HerdrAppConfigSource
import dev.taxilane.domain.io.HerdrAppWorktreeStore
import dev.taxilane.domain.model.HerdrAppCheckout
import dev.taxilane.domain.model.HerdrAppWorktrees
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.TaxilaneRemoval
import dev.taxilane.domain.model.canonicalDirectory
import dev.taxilane.domain.model.joinPath
import dev.taxilane.domain.model.normalizePath
import dev.taxilane.domain.model.resolveAgainst
import dev.taxilane.domain.model.runSuspendCatching
import dev.taxilane.domain.model.sameDirectory
import java.time.Duration
import java.time.Instant

interface HerdrAppWorktreeActions {

    fun projects(): List<Project>

    fun isProvisioned(path: String): Boolean

    suspend fun describe(path: String): HerdrAppCheckout

    suspend fun provision(project: Project, path: String): Result<Unit>

    suspend fun deleteMergedBranch(project: Project, branch: String): Result<BranchDeletion?>
}

data class HerdrAppBranchOutcome(val checkout: HerdrAppCheckout, val deletion: BranchDeletion)

data class HerdrAppSyncFailure(val path: String, val error: Throwable)

data class HerdrAppSync(
    val provisioned: List<String> = emptyList(),
    val branches: List<HerdrAppBranchOutcome> = emptyList(),
    val failures: List<HerdrAppSyncFailure> = emptyList(),
) {
    val changed: Boolean get() = provisioned.isNotEmpty() || branches.any { it.deletion == BranchDeletion.Deleted }
}

class SyncHerdrAppWorktreesUseCase(
    private val app: HerdrAppClient,
    private val config: HerdrAppConfigSource,
    private val store: HerdrAppWorktreeStore,
    private val files: FileManager,
    private val actions: HerdrAppWorktreeActions,
    private val clock: () -> Instant,
) {
    suspend operator fun invoke(): Result<HerdrAppSync> = runSuspendCatching {
        val configured = config.worktreesRoot()?.takeIf { app.isInstalled() } ?: return@runSuspendCatching HerdrAppSync()
        val root = canonicalDirectory(configured)
        val listed = checkoutsIn(root) ?: return@runSuspendCatching HerdrAppSync()
        val state = store.read()
        if (state.folder == null || normalizePath(state.folder) != normalizePath(root)) {
            val baseline = listed.map { actions.describe(it) }
            store.update { it.copy(folder = root, checkouts = baseline, pending = emptyList()) }
            HerdrAppSync()
        } else {
            sync(state, listed)
        }
    }

    private suspend fun sync(state: HerdrAppWorktrees, listed: List<String>): HerdrAppSync {
        val known = state.checkouts.map { it.path }.toSet()
        val (confirmed, waiting) = listed.filter { it !in known }.partition { it in state.pending && !isBeingCreated(it) }
        val failures = mutableListOf<HerdrAppSyncFailure>()
        val added = confirmed.mapNotNull { path ->
            runSuspendCatching { actions.describe(path) }.onFailure { failures += HerdrAppSyncFailure(path, it) }.getOrNull()
        }
        val retried = confirmed.filter { path -> added.none { it.path == path } }
        val gone = state.checkouts.filter { it.path !in listed }
        val (removedByTaxilane, removedElsewhere) = gone.partition { checkout ->
            state.removedByTaxilane.any { sameDirectory(it.path, checkout.path) }
        }
        val projects = actions.projects()
        val provisioned = added.filter { checkout ->
            val project = projectOf(checkout, projects) ?: return@filter false
            runSuspendCatching { !actions.isProvisioned(checkout.path) && actions.provision(project, checkout.path).map { true }.getOrThrow() }
                .onFailure { failures += HerdrAppSyncFailure(checkout.path, it) }
                .getOrDefault(false)
        }
        val branches = removedElsewhere.mapNotNull { checkout ->
            val branch = checkout.branch ?: return@mapNotNull null
            val project = projectOf(checkout, projects) ?: return@mapNotNull null
            runSuspendCatching { actions.deleteMergedBranch(project, branch).getOrThrow() }
                .onFailure { failures += HerdrAppSyncFailure(checkout.path, it) }
                .getOrNull()?.let { HerdrAppBranchOutcome(checkout, it) }
        }
        store.update { current ->
            current.copy(
                checkouts = current.checkouts.filter { it.path in listed } + added,
                pending = waiting + retried,
                removedByTaxilane = current.removedByTaxilane.filter { removal ->
                    removal.isRecent(clock()) && removedByTaxilane.none { sameDirectory(it.path, removal.path) }
                },
            )
        }
        return HerdrAppSync(provisioned.map { it.path }, branches, failures)
    }

    private fun projectOf(checkout: HerdrAppCheckout, projects: List<Project>): Project? {
        val repository = checkout.repository ?: return null
        return projects.firstOrNull { sameDirectory(it.config.baseRepositoryPath, repository) }
    }

    private fun checkoutsIn(root: String): List<String>? =
        files.listNames(root)?.let { repositories ->
            repositories.sorted().flatMap { repository ->
                val folder = joinPath(root, repository)
                files.listNames(folder).orEmpty().sorted().map { joinPath(folder, it) }
            }.filter { files.exists(joinPath(it, ".git")) && !files.isDirectory(joinPath(it, ".git")) }
        }

    private fun isBeingCreated(path: String): Boolean {
        val gitDir = files.readText(joinPath(path, ".git")).orEmpty().lineSequence().firstOrNull { it.startsWith(GITDIR) } ?: return false
        val admin = resolveAgainst(path, gitDir.removePrefix(GITDIR).trim())
        return files.readText(joinPath(admin, "locked")).orEmpty().contains(INITIALIZING)
    }
}

private val REMOVAL_MEMORY: Duration = Duration.ofDays(1)
private const val GITDIR = "gitdir:"
private const val INITIALIZING = "initializing"


private fun TaxilaneRemoval.isRecent(now: Instant): Boolean = atMillis >= now.minus(REMOVAL_MEMORY).toEpochMilli()

fun recordTaxilaneRemoval(store: HerdrAppWorktreeStore, path: String, at: Instant) {
    store.update { state ->
        state.copy(removedByTaxilane = state.removedByTaxilane.filter { it.isRecent(at) } + TaxilaneRemoval(path, at.toEpochMilli()))
    }
}
