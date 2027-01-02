package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandExecutionException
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
    val facts = repositoryFacts(
        git("rev-parse", "--show-object-format", "--absolute-git-dir", "$forkPoint^{tree}", "$branch^{tree}", "$target^{tree}"),
    )
    return facts != null && facts[FORK_TREE] != facts[BRANCH_TREE] &&
        replaceableMergeDrivers(git("config", "--null", "--name-only", "--get-regexp", MERGE_DRIVER_KEYS))?.let { drivers ->
            val commands = MergeCommands(
                git = { failingOnTimeout(executor, listOf("git") + it, workingDirectory) },
                commitTree = { failingOnTimeout(executor, listOf("git", "commit-tree", it, "-m", "base"), workingDirectory, SQUASH_COMMIT_ENVIRONMENT) },
                mergeTree = { failingOnTimeout(executor, mergeAsPlainText(facts[OBJECT_FORMAT], drivers, it), facts[GIT_DIRECTORY]) },
            )
            val merged = MergedBranch(branch, target, forkPoint, facts[BRANCH_TREE], facts[TARGET_TREE])
            val merge = commands.mergeTree(listOf(target, branch))
            when (merge.exitCode) {
                MERGE_CLEAN -> mergedTree(merge) == merged.targetTree && holdsNoEarlierState(commands, merged)
                MERGE_CONFLICTS -> false
                else -> holdsChangesByPatch(executor, workingDirectory, branch, target, forkPoint)
            }
        } == true
}

private suspend fun failingOnTimeout(
    executor: ShellCommandExecutor,
    command: List<String>,
    directory: String,
    environment: Map<String, String> = emptyMap(),
): CommandResult =
    try {
        executor.executeWithin(command, CommandTimeouts.GIT_READ, directory, environment)
    } catch (error: CommandExecutionException.TimedOut) {
        CommandResult(command, MERGE_CONFLICTS, stdout = "", stderr = error.message)
    }

private fun replaceableMergeDrivers(configured: CommandResult): Set<String>? {
    val keys = configured.stdout.split(NULL_CHARACTER).filter { it.isNotEmpty() }
    return (BUILT_IN_MERGE_DRIVERS + keys).toSet()
        .takeIf { configured.exitCode in CONFIG_READ && keys.none { key -> '=' in key } }
}

private fun mergeAsPlainText(objectFormat: String, drivers: Set<String>, arguments: List<String>): List<String> =
    listOf(
        "git",
        "--git-dir=.",
        "--attr-source=${EMPTY_TREES[objectFormat] ?: EMPTY_TREES.getValue("sha1")}",
        "-c", "core.attributesFile=",
        "-c", "merge.renormalize=false",
        "-c", "merge.default=",
    ) + drivers.flatMap { listOf("-c", "$it=$TEXT_MERGE") } + listOf("merge-tree", "--write-tree") + arguments

private fun repositoryFacts(result: CommandResult): List<String>? =
    result.stdout.lines().map { it.trim() }.filter { it.isNotEmpty() }
        .takeIf { result.isSuccess && it.size == REPOSITORY_FACTS }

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

internal fun objectId(result: CommandResult): String? =
    result.stdout.trim().takeIf { result.isSuccess && it.isNotEmpty() }

private const val NULL_CHARACTER = '\u0000'
private const val MERGE_DRIVER_KEYS = "^merge\\..*\\.driver$"
private const val TEXT_MERGE = "git merge-file -q --marker-size=%L %A %O %B || { test $? -lt 128 || cat %O > %A; exit 1; }"
private const val REPOSITORY_FACTS = 5
private const val OBJECT_FORMAT = 0
private const val GIT_DIRECTORY = 1
private const val FORK_TREE = 2
private const val BRANCH_TREE = 3
private const val TARGET_TREE = 4

private val CONFIG_READ = setOf(0, 1)
private val BUILT_IN_MERGE_DRIVERS = listOf("merge.union.driver", "merge.binary.driver")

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
