package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor

internal suspend fun holdsChangesOf(
    executor: ShellCommandExecutor,
    workingDirectory: String,
    branch: String,
    target: String,
): Boolean {
    suspend fun execute(command: List<String>) = executor.executeWithin(command, CommandTimeouts.GIT_READ, workingDirectory)
    suspend fun git(vararg args: String) = execute(listOf("git", *args))
    val forkPoint = objectId(git("merge-base", target, branch)) ?: return false
    val trees = treeIds(git("rev-parse", "--show-object-format", "$forkPoint^{tree}", "$branch^{tree}", "$target^{tree}"))
    return trees != null && trees[FORK_TREE] != trees[BRANCH_TREE] &&
        mergeLeavesTarget(execute(mergeAsPlainText(trees[OBJECT_FORMAT], target, branch)), trees[TARGET_TREE]) {
            holdsChangesByPatch(executor, workingDirectory, branch, target, forkPoint)
        }
}

private suspend fun mergeLeavesTarget(merge: CommandResult, targetTree: String, olderGit: suspend () -> Boolean): Boolean =
    when (merge.exitCode) {
        MERGE_CLEAN -> merge.stdout.lineSequence().first().trim() == targetTree
        MERGE_CONFLICTS -> false
        else -> olderGit()
    }

private fun mergeAsPlainText(objectFormat: String, target: String, branch: String): List<String> = listOf(
    "git",
    "--attr-source=${EMPTY_TREES[objectFormat] ?: EMPTY_TREES.getValue("sha1")}",
    "-c", "core.attributesFile=",
    "-c", "merge.renormalize=false",
    "-c", "merge.default=",
    "merge-tree", "--write-tree", target, branch,
)

private fun treeIds(result: CommandResult): List<String>? =
    result.stdout.lines().map { it.trim() }.filter { it.isNotEmpty() }
        .takeIf { result.isSuccess && it.size == TREE_COUNT }

private suspend fun holdsChangesByPatch(
    executor: ShellCommandExecutor,
    workingDirectory: String,
    branch: String,
    target: String,
    forkPoint: String,
): Boolean =
    unmatchedCommits(executor, workingDirectory, branch, target) == 0 ||
        squashMatches(executor, workingDirectory, branch, target, forkPoint)

private suspend fun squashMatches(
    executor: ShellCommandExecutor,
    workingDirectory: String,
    branch: String,
    target: String,
    forkPoint: String,
): Boolean {
    val squashed = objectId(
        executor.executeWithin(
            listOf("git", "commit-tree", "$branch^{tree}", "-p", forkPoint, "-m", "squash"),
            CommandTimeouts.GIT_READ,
            workingDirectory,
            SQUASH_COMMIT_ENVIRONMENT,
        ),
    ) ?: return false
    return unmatchedCommits(executor, workingDirectory, squashed, target) == 0
}

private suspend fun unmatchedCommits(executor: ShellCommandExecutor, workingDirectory: String, branch: String, target: String): Int? {
    val result = executor.executeWithin(
        listOf("git", "rev-list", "--cherry-pick", "--right-only", "--count", "$target...$branch"),
        CommandTimeouts.GIT_READ,
        workingDirectory,
    )
    return if (result.isSuccess) result.stdout.trim().toIntOrNull() else null
}

private fun objectId(result: CommandResult): String? =
    result.stdout.trim().takeIf { result.isSuccess && it.isNotEmpty() }

private const val MERGE_CLEAN = 0
private const val MERGE_CONFLICTS = 1
private const val TREE_COUNT = 4
private const val OBJECT_FORMAT = 0
private const val FORK_TREE = 1
private const val BRANCH_TREE = 2
private const val TARGET_TREE = 3

private val EMPTY_TREES = mapOf(
    "sha1" to "4b825dc642cb6eb9a060e54bf8d69288fbee4904",
    "sha256" to "6ef19b41225c5369f1c104d45d8d85efa9b057b53b14b4b9b939dd74decc5321",
)

private const val SQUASH_IDENTITY = "taxilane"
private const val SQUASH_DATE = "@0 +0000"

internal val SQUASH_COMMIT_ENVIRONMENT = mapOf(
    "GIT_AUTHOR_NAME" to SQUASH_IDENTITY,
    "GIT_AUTHOR_EMAIL" to SQUASH_IDENTITY,
    "GIT_AUTHOR_DATE" to SQUASH_DATE,
    "GIT_COMMITTER_NAME" to SQUASH_IDENTITY,
    "GIT_COMMITTER_EMAIL" to SQUASH_IDENTITY,
    "GIT_COMMITTER_DATE" to SQUASH_DATE,
)
