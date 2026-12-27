package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.model.isObjectId

private const val MERGED_PULL_REQUEST_KEY = "taxilane-merged-pr"
private const val RECORD_PARTS = 2

private fun mergedPullRequestKey(branch: String): String = "branch.$branch.$MERGED_PULL_REQUEST_KEY"

internal suspend fun isMergedByPullRequest(executor: ShellCommandExecutor, directory: String, branch: String?, target: String, tip: String): Boolean {
    val record = branch?.let { configValue(executor, directory, mergedPullRequestKey(it)) }?.split(' ').orEmpty()
    return record.size == RECORD_PARTS && record.all(::isObjectId) &&
        commitsOf(executor, directory, listOf(tip)) == record.take(1) &&
        containsCommit(executor, directory, target, record.last())
}

internal suspend fun recordMergedPullRequest(executor: ShellCommandExecutor, directory: String, branch: String, tip: String, mergeCommit: String): Boolean =
    git(executor, directory, listOf("config", mergedPullRequestKey(branch), "$tip $mergeCommit")).isSuccess

internal suspend fun containsCommit(executor: ShellCommandExecutor, directory: String, target: String, commit: String): Boolean =
    git(executor, directory, listOf("merge-base", "--is-ancestor", commit, target)).isSuccess

internal suspend fun commitsOf(executor: ShellCommandExecutor, directory: String, refs: List<String>): List<String>? {
    val result = git(executor, directory, listOf("rev-parse") + refs.map { "$it^{commit}" })
    return result.stdout.lines().map { it.trim() }.filter { it.isNotEmpty() }
        .takeIf { result.isSuccess && it.size == refs.size }
}

internal suspend fun publishedNameOf(executor: ShellCommandExecutor, directory: String, branch: String, targets: Set<String>): String? {
    val remote = configValue(executor, directory, "branch.$branch.remote")
    val published = configValue(executor, directory, "branch.$branch.merge")?.removePrefix("refs/heads/")
    return when {
        remote == null || remote == "." -> null
        published !in targets -> published
        else -> branch.takeIf { git(executor, directory, listOf("show-ref", "--verify", "--quiet", "refs/remotes/$remote/$branch")).isSuccess }
    }
}

private suspend fun configValue(executor: ShellCommandExecutor, directory: String, key: String): String? {
    val result = git(executor, directory, listOf("config", "--get", key))
    return result.stdout.trim().takeIf { result.isSuccess && it.isNotEmpty() }
}

private suspend fun git(executor: ShellCommandExecutor, directory: String, args: List<String>): CommandResult =
    executor.executeWithin(listOf("git") + args, CommandTimeouts.GIT_READ, workingDirectory = directory)
