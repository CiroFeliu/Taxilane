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
import dev.taxilane.domain.model.canonicalKey
import dev.taxilane.domain.model.canonicalPath
import dev.taxilane.domain.model.isInsideDirectory
import dev.taxilane.domain.model.joinPath
import dev.taxilane.domain.model.normalizePath
import dev.taxilane.domain.model.resolveAgainst
import dev.taxilane.domain.model.runSuspendCatching
import dev.taxilane.domain.model.sameDirectory
import java.time.Instant

interface HerdrAppWorktreeActions {

    fun projects(): List<Project>

    fun isProvisioned(path: String): Boolean

    suspend fun describe(path: String): HerdrAppCheckout

    suspend fun provision(project: Project, path: String): Result<Unit>

    suspend fun deleteMergedBranch(project: Project, branch: String): Result<BranchDeletion?>

    fun deletesMergedBranches(): Boolean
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
) {
    suspend operator fun invoke(): Result<HerdrAppSync> = runSuspendCatching {
        val configured = config.worktreesRoot()?.takeIf { app.isInstalled() } ?: return@runSuspendCatching HerdrAppSync()
        val root = canonicalDirectory(configured)
        val listing = checkoutsIn(root) ?: return@runSuspendCatching HerdrAppSync()
        val state = store.read()
        if (state.folder == null || normalizePath(state.folder) != normalizePath(root)) {
            val baseline = listing.checkouts.map { actions.describe(it) }
            store.update { it.copy(folder = root, checkouts = baseline, pending = emptyList()) }
            HerdrAppSync()
        } else {
            sync(state, listing)
        }
    }

    private suspend fun sync(state: HerdrAppWorktrees, listing: CheckoutListing): HerdrAppSync {
        val listed = listing.checkouts
        val known = state.checkouts.map { it.path }.toSet()
        val (confirmed, waiting) = listed.filter { it !in known }.partition { it in state.pending && !isBeingCreated(it) }
        val failures = mutableListOf<HerdrAppSyncFailure>()
        val added = confirmed.mapNotNull { path ->
            runSuspendCatching { actions.describe(path) }.onFailure { failures += HerdrAppSyncFailure(path, it) }.getOrNull()
        }
        val retried = confirmed.filter { path -> added.none { it.path == path } }
        val gone = state.checkouts.filter { it.path !in listed && !listing.isUnknown(it.path) }
        val removedPaths = state.removedByTaxilane.map { canonicalKey(it.path) }.toSet()
        val removedElsewhere = gone.filter { canonicalKey(it.path) !in removedPaths }
        val projects = actions.projects()
        val provisioned = added.filter { checkout ->
            val project = projectOf(checkout, projects) ?: return@filter false
            runSuspendCatching { !actions.isProvisioned(checkout.path) && actions.provision(project, checkout.path).map { true }.getOrThrow() }
                .onFailure { failures += HerdrAppSyncFailure(checkout.path, it) }
                .getOrDefault(false)
        }
        val deletable = removedElsewhere.takeIf { it.isNotEmpty() && actions.deletesMergedBranches() }.orEmpty()
        val branches = deletable.mapNotNull { checkout ->
            val branch = checkout.branch ?: return@mapNotNull null
            val project = projectOf(checkout, projects) ?: return@mapNotNull null
            runSuspendCatching { actions.deleteMergedBranch(project, branch).getOrThrow() }
                .onFailure { failures += HerdrAppSyncFailure(checkout.path, it) }
                .getOrNull()?.let { HerdrAppBranchOutcome(checkout, it) }
        }
        val stillThere = state.checkouts.filter { it.path in listed || listing.isUnknown(it.path) }.map { canonicalKey(it.path) }.toSet()
        store.update { current ->
            current.copy(
                checkouts = current.checkouts.filter { it.path in listed || listing.isUnknown(it.path) } + added,
                pending = waiting + retried,
                removedByTaxilane = current.removedByTaxilane.filter { canonicalKey(it.path) in stillThere },
            )
        }
        return HerdrAppSync(provisioned.map { it.path }, branches, failures)
    }

    private fun projectOf(checkout: HerdrAppCheckout, projects: List<Project>): Project? {
        val repository = checkout.repository ?: return null
        return projects.firstOrNull { sameDirectory(it.config.baseRepositoryPath, repository) }
    }

    private fun checkoutsIn(root: String): CheckoutListing? {
        val repositories = files.listNames(root) ?: return null
        val folders = repositories.sorted().map { joinPath(root, it) }.associateWith { files.listNames(it) }
        val checkouts = folders.flatMap { (folder, names) -> names.orEmpty().sorted().map { joinPath(folder, it) } }
            .filter { files.exists(joinPath(it, ".git")) && !files.isDirectory(joinPath(it, ".git")) }
        return CheckoutListing(checkouts, folders.filterValues { it == null }.keys)
    }

    private fun isBeingCreated(path: String): Boolean {
        val gitDir = files.readText(joinPath(path, ".git")).orEmpty().lineSequence().firstOrNull { it.startsWith(GITDIR) } ?: return false
        val admin = resolveAgainst(path, gitDir.removePrefix(GITDIR).trim())
        return files.readText(joinPath(admin, "locked")).orEmpty().contains(INITIALIZING)
    }
}

private class CheckoutListing(val checkouts: List<String>, private val unreadableFolders: Set<String>) {
    fun isUnknown(path: String): Boolean = unreadableFolders.any { isInsideDirectory(path, it) }
}

private const val GITDIR = "gitdir:"
private const val INITIALIZING = "initializing"

fun recordTaxilaneRemoval(store: HerdrAppWorktreeStore, path: String, at: Instant) {
    val removed = canonicalPath(path)
    val key = canonicalKey(removed)
    store.update { state ->
        val tracked = state.checkouts.any { canonicalKey(it.path) == key }
        val recorded = state.removedByTaxilane.any { canonicalKey(it.path) == key }
        if (tracked && !recorded) state.copy(removedByTaxilane = state.removedByTaxilane + TaxilaneRemoval(removed, at.toEpochMilli())) else state
    }
}
