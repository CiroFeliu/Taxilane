package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.GitHubClient
import dev.taxilane.domain.model.Divergence
import dev.taxilane.domain.model.MainBranch
import dev.taxilane.domain.model.MergedPullRequest
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeStatus
import dev.taxilane.domain.model.runSuspendCatching
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.ConcurrentHashMap

data class MergeLookup(
    val worktree: Worktree,
    val status: WorktreeStatus,
    val mainBranch: MainBranch?,
    val base: MainBranch?,
) {
    internal val targets: List<String>
        get() = listOfNotNull(
            mainBranch?.takeIf { status.mainBranch.isDiverged() }?.ref,
            base?.takeIf { status.base.isDiverged() }?.ref,
        ).distinct()

    private fun Divergence?.isDiverged(): Boolean = this != null && ahead > 0 && behind > 0
}

class RecordMergedPullRequestUseCase(
    private val executor: ShellCommandExecutor,
    private val gitHub: GitHubClient,
    private val now: () -> Long,
) {
    private val lastAsked = ConcurrentHashMap<Pair<String, String>, List<String>>()
    private val lastFailure = ConcurrentHashMap<String, Long>()
    private val configWrites = Mutex()
    private val lookupPermits = Semaphore(MAX_PARALLEL_LOOKUPS)

    suspend operator fun invoke(repository: String, lookup: MergeLookup): Result<Boolean> = runSuspendCatching {
        val branch = lookup.worktree.branch
        branch != null && isEligible(lookup) && !isWaitingAfterFailure(repository) && ask(repository, lookup, branch)
    }

    private fun isEligible(lookup: MergeLookup): Boolean =
        !lookup.worktree.isMain && !lookup.worktree.isLocked && !lookup.status.isMerged && lookup.targets.isNotEmpty()

    private fun isWaitingAfterFailure(repository: String): Boolean =
        lastFailure[repository]?.let { now() - it < WAIT_AFTER_FAILURE_MILLIS } == true

    private suspend fun ask(repository: String, lookup: MergeLookup, branch: String): Boolean {
        val key = repository to branch
        val commits = commitsOf(executor, lookup.worktree.path, listOf("refs/heads/$branch") + lookup.targets)
        if (commits == null || lastAsked.put(key, commits) == commits) return false
        var recorded: Boolean? = null
        try {
            recorded = publishedNameOf(executor, lookup.worktree.path, branch, setOfNotNull(lookup.mainBranch?.name, lookup.base?.name))
                ?.let { mergedPullRequests(repository, lookup.worktree.path, it) }
                ?.let { record(it, lookup, branch, tip = commits.first()) }
        } finally {
            if (recorded == null) lastAsked.remove(key, commits)
        }
        return recorded == true
    }

    private suspend fun mergedPullRequests(repository: String, directory: String, published: String): List<MergedPullRequest>? =
        lookupPermits.withPermit {
            if (isWaitingAfterFailure(repository)) return@withPermit null
            gitHub.mergedPullRequests(directory, published).also { if (it == null) lastFailure[repository] = now() }
        }

    private suspend fun record(pullRequests: List<MergedPullRequest>, lookup: MergeLookup, branch: String, tip: String): Boolean? {
        val directory = lookup.worktree.path
        val merge = pullRequests.filter { tip in it.commits }.map { it.mergeCommit }
            .firstOrNull { merge -> lookup.targets.any { containsCommit(executor, directory, it, merge) } }
            ?: return false
        return configWrites.withLock { recordMergedPullRequest(executor, directory, branch, tip, merge) }.takeIf { it }
    }

    private companion object {
        const val MAX_PARALLEL_LOOKUPS = 4
        const val WAIT_AFTER_FAILURE_MILLIS = 10 * 60 * 1000L
    }
}
