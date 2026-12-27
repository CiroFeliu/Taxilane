package dev.taxilane.cli

import dev.taxilane.domain.model.MainBranch
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeStatus
import dev.taxilane.domain.usecase.AgentDetection
import dev.taxilane.domain.usecase.GroupWorktreeGit
import dev.taxilane.domain.usecase.MergeLookup
import dev.taxilane.domain.usecase.MultirepoMember
import dev.taxilane.domain.usecase.MultirepoState
import dev.taxilane.domain.usecase.ReadGroupsUseCase
import dev.taxilane.domain.usecase.baseFor
import dev.taxilane.engine.TaxilaneEngine
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

internal class CleanupStatuses(private val engine: TaxilaneEngine) {

    suspend fun read(config: ProjectConfig, worktrees: List<Worktree>, mainBranch: MainBranch?): Map<Worktree, Result<WorktreeStatus>> {
        val bases = engine.project(config).resolveRecordedBases()
        val reads = worktrees.filterNot { it.isMain || it.isPrunable || it.isLocked }.associateWith { worktree ->
            bases.baseFor(worktree.branch, mainBranch).fold({ engine.readWorktreeStatus(worktree, mainBranch, it) }, { Result.failure(it) })
        }
        return reads.entries.toList().mapTogether { (worktree, read) ->
            worktree to read.afterAskingGitHub(config, worktree, mainBranch, bases.baseFor(worktree.branch, mainBranch).getOrNull())
        }.toMap()
    }

    suspend fun readGroups(readGroups: ReadGroupsUseCase, members: List<MultirepoMember>): MultirepoState {
        val git = readGroups.readGit(members)
        val mainBranches = members.associate { it.alias to engine.project(it.config).resolveMainBranch().getOrNull() }
        val states = git.states.mapTogether { it.afterAskingGitHub(mainBranches[it.member.alias]) }
        return readGroups.withAgents(git.copy(states = states), AgentDetection.NONE)
    }

    private suspend fun GroupWorktreeGit.afterAskingGitHub(mainBranch: MainBranch?): GroupWorktreeGit =
        copy(status = status?.afterAskingGitHub(member.config, member.worktree, mainBranch, base))

    private suspend fun Result<WorktreeStatus>.afterAskingGitHub(
        config: ProjectConfig,
        worktree: Worktree,
        mainBranch: MainBranch?,
        base: MainBranch?,
    ): Result<WorktreeStatus> {
        val status = getOrNull() ?: return this
        val isRecorded = engine.project(config).recordMergedPullRequest(MergeLookup(worktree, status, mainBranch, base)).getOrDefault(false)
        return if (isRecorded) engine.readWorktreeStatus(worktree, mainBranch, base) else this
    }

    private suspend fun <T, R> List<T>.mapTogether(transform: suspend (T) -> R): List<R> =
        coroutineScope { map { async { transform(it) } }.awaitAll() }
}
