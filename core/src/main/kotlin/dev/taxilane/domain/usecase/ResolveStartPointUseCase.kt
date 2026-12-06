package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.model.FetchedStartPoint
import dev.taxilane.domain.model.OriginComparison
import dev.taxilane.domain.model.OriginRelation
import dev.taxilane.domain.model.REMOTE_PREFIX
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.runSuspendCatching

class ResolveStartPointUseCase(
    private val executor: ShellCommandExecutor,
) {
    suspend operator fun invoke(directory: String, ref: String): Result<String> = runSuspendCatching {
        if (isOptionLikeRef(ref)) throw WorktreeError.InvalidRef(ref)
        val result = executor.executeWithin(
            command = listOf("git", "rev-parse", "--verify", "--quiet", "$ref^{commit}"),
            timeout = CommandTimeouts.GIT_READ,
            workingDirectory = directory,
        )
        val commit = result.stdout.trim()
        if (!result.isSuccess || commit.isEmpty()) {
            throw WorktreeError.StartPointNotFound(ref)
        }
        commit
    }

    suspend fun afterFetch(directory: String, ref: String): Result<FetchedStartPoint> = runSuspendCatching {
        val commit = invoke(directory, ref).getOrThrow()
        runSuspendCatching { localBranchOf(directory, ref)?.let { branch -> compareWithOrigin(directory, branch, commit) } }.getOrNull()
            ?: FetchedStartPoint(commit)
    }

    private suspend fun compareWithOrigin(directory: String, branch: String, local: String): FetchedStartPoint? {
        val originRef = "$REMOTE_PREFIX$branch"
        val remote = commitOf(directory, "refs/remotes/$originRef")?.takeIf { it != local } ?: return null
        val relation = when {
            isAncestor(directory, local, remote) -> OriginRelation.BEHIND
            isAncestor(directory, remote, local) -> OriginRelation.AHEAD
            else -> OriginRelation.DIVERGED
        }
        val start = if (relation == OriginRelation.BEHIND) remote else local
        return FetchedStartPoint(start, OriginComparison(branch, originRef, relation))
    }

    private suspend fun localBranchOf(directory: String, ref: String): String? {
        val result = git(directory, "rev-parse", "--verify", "--quiet", "--symbolic-full-name", ref)
        val fullRef = result.stdout.trim()
        return fullRef.removePrefix(LOCAL_BRANCHES).takeIf { result.isSuccess && fullRef.startsWith(LOCAL_BRANCHES) }
    }

    private suspend fun commitOf(directory: String, ref: String): String? =
        git(directory, "rev-parse", "--verify", "--quiet", "$ref^{commit}").let { result ->
            result.stdout.trim().takeIf { result.isSuccess && it.isNotEmpty() }
        }

    private suspend fun isAncestor(directory: String, ancestor: String, descendant: String): Boolean {
        val result = git(directory, "merge-base", "--is-ancestor", ancestor, descendant)
        if (result.exitCode > 1) throw WorktreeError.GitCommandFailed(result.command, result.exitCode, result.stderr)
        return result.isSuccess
    }

    private suspend fun git(directory: String, vararg args: String) =
        executor.executeWithin(listOf("git", *args), CommandTimeouts.GIT_READ, workingDirectory = directory)

    suspend fun describe(directory: String, commit: String): String? {
        val result = executor.executeWithin(
            command = listOf("git", "log", "-1", "--format=%h %s", commit),
            timeout = CommandTimeouts.GIT_READ,
            workingDirectory = directory,
        )
        return result.stdout.trim().takeIf { result.isSuccess && it.isNotEmpty() }
    }
}

private const val LOCAL_BRANCHES = "refs/heads/"
