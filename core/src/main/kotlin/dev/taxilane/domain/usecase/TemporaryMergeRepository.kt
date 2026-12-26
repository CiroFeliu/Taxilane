package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.joinPath

internal class TemporaryMerge(
    val conflicts: Set<String>,
    private val first: Map<String, TreeChange>,
    private val second: Map<String, TreeChange>,
) {
    fun changedDifferently(path: String): Boolean {
        val changes = changesOf(path)
        return changes.size == 2 && !missing(path) && changes.first().content != changes.last().content
    }

    fun missing(path: String): Boolean = changesOf(path).any { it.deleted }

    fun missingOnOneSide(path: String): Boolean = changesOf(path).let { changes -> changes.size == 2 && changes.count { it.deleted } == 1 }

    private fun changesOf(path: String): List<TreeChange> = listOfNotNull(first[path], second[path])
}

internal class TreeChange(val content: String, val deleted: Boolean)

internal class TemporaryMergeRepository(
    private val folder: String,
    private val executor: ShellCommandExecutor,
    private val fileManager: FileManager,
) {
    private val gitDirectory = joinPath(folder, "repository")
    private val objects = joinPath(gitDirectory, "objects")
    private val emptyConfig = joinPath(folder, "gitconfig")
    private val isolated = mapOf("GIT_CONFIG_GLOBAL" to emptyConfig, "GIT_CONFIG_NOSYSTEM" to "1", "GIT_ATTR_NOSYSTEM" to "1")

    suspend fun create(repositoryPath: String) {
        val (objectFormat, sharedObjects, shallow) = executor.gitOutput(
            listOf("git", "rev-parse", "--path-format=absolute", "--show-object-format", "--git-path", "objects", "--git-path", "shallow"),
            repositoryPath,
        ).lines()
        fileManager.writeText(emptyConfig, "")
        executor.gitOutput(
            listOf("git", "init", "--quiet", "--bare", "--object-format=$objectFormat", "--template=", gitDirectory),
            folder,
            isolated,
        )
        fileManager.writeText(joinPath(objects, "info", "alternates"), "$sharedObjects\n")
        if (fileManager.exists(shallow)) fileManager.copy(shallow, joinPath(gitDirectory, "shallow"))
    }

    suspend fun commitOf(worktreePath: String, number: Int): String {
        val index = joinPath(folder, "index-$number")
        val environment = SQUASH_COMMIT_ENVIRONMENT + mapOf("GIT_INDEX_FILE" to index, "GIT_OBJECT_DIRECTORY" to objects)
        suspend fun git(vararg arguments: String): String =
            executor.gitOutput(listOf("git") + withoutSideEffects() + arguments, worktreePath, environment).trim()

        val worktreeIndex = executor.gitOutput(listOf("git", "rev-parse", "--path-format=absolute", "--git-path", "index"), worktreePath)
        fileManager.copy(worktreeIndex.trim(), index)
        git("add", "--all", "--sparse")
        return git("commit-tree", git("write-tree"), "-p", "HEAD", "-m", "worktree")
    }

    suspend fun merge(first: String, second: String): TemporaryMerge {
        val command = inRepository("merge-tree", "--write-tree", "--name-only", "--no-messages", "-z", first, second)
        val merge = executor.executeWithin(command, CommandTimeouts.GIT_READ, folder, isolated)
        if (merge.exitCode != MERGE_CLEAN && merge.exitCode != MERGE_CONFLICTS) throw gitFailure(merge)
        val common = executor.gitOutput(inRepository("merge-base", first, second), folder, isolated).trim()
        return TemporaryMerge(nulSeparated(merge.stdout).drop(1).toSet(), changes(common, first), changes(common, second))
    }

    private suspend fun changes(from: String, to: String): Map<String, TreeChange> {
        val command = inRepository("diff-tree", "-r", "--raw", "--no-abbrev", "--no-renames", "-z", from, to)
        return nulSeparated(executor.gitOutput(command, folder, isolated)).chunked(2) { (change, path) ->
            val fields = change.split(' ')
            path to TreeChange(content = fields[NEW_CONTENT_FIELD], deleted = fields.last() == DELETED)
        }.toMap()
    }

    private fun inRepository(vararg arguments: String): List<String> =
        listOf("git", "--git-dir=$gitDirectory", "-c", "core.attributesFile=") + arguments

    private fun withoutSideEffects(): List<String> = listOf(
        "-c", "core.hooksPath=${joinPath(folder, "hooks")}",
        "-c", "core.fsmonitor=false",
        "-c", "core.splitIndex=false",
        "-c", "core.safecrlf=false",
        "-c", "lfs.storage=${joinPath(folder, "lfs")}",
    )

    private companion object {
        const val MERGE_CLEAN = 0
        const val MERGE_CONFLICTS = 1
        const val NEW_CONTENT_FIELD = 3
        const val DELETED = "D"
    }
}

internal suspend fun ShellCommandExecutor.gitOutput(
    command: List<String>,
    workingDirectory: String,
    environment: Map<String, String> = emptyMap(),
): String {
    val result = executeWithin(command, CommandTimeouts.GIT_READ, workingDirectory, environment)
    if (!result.isSuccess) throw gitFailure(result)
    return result.stdout
}

private fun gitFailure(result: CommandResult) = WorktreeError.GitCommandFailed(result.command, result.exitCode, result.stderr)
