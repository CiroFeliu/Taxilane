package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandResult

internal data class MergedBranch(
    val branch: String,
    val target: String,
    val forkPoint: String,
    val branchTree: String,
    val targetTree: String,
)

internal class MergeCommands(
    val git: suspend (arguments: List<String>) -> CommandResult,
    val commitTree: suspend (tree: String) -> CommandResult,
    val mergeTree: suspend (arguments: List<String>) -> CommandResult,
)

internal suspend fun holdsNoEarlierState(commands: MergeCommands, merged: MergedBranch): Boolean {
    val candidates = commitsThatChangedDifferingFiles(commands, merged)?.takeIf { it.size <= MAXIMUM_CANDIDATES }
    val bases = candidates?.let { upToDateTrees(commands, merged.forkPoint, it) } ?: return false
    return (bases - merged.branchTree).all { tree ->
        val merge = objectId(commands.commitTree(tree))?.let { base ->
            commands.mergeTree(listOf("--merge-base=$base", merged.target, merged.branch))
        }
        merge != null && merge.exitCode == MERGE_CLEAN && mergedTree(merge) == merged.targetTree
    }
}

private suspend fun upToDateTrees(commands: MergeCommands, forkPoint: String, commits: List<String>): Set<String>? {
    val trees = mutableSetOf<String>()
    for (commit in commits) {
        trees += upToDateTree(commands.mergeTree(listOf(forkPoint, commit))) ?: return null
    }
    return trees
}

internal fun mergedTree(merge: CommandResult): String =
    merge.stdout.lineSequence().first().trim()

private suspend fun commitsThatChangedDifferingFiles(commands: MergeCommands, merged: MergedBranch): List<String>? {
    val history = commands.git(listOf("log", "--format=%x01%H", "--no-show-signature", "-c") + CHANGED_FILES + "${merged.forkPoint}..${merged.branch}" + "--")
    val difference = commands.git(listOf("diff") + CHANGED_FILES + merged.branch + merged.target + "--")
    if (!history.isSuccess || !difference.isSuccess) return null
    val differing = entries(difference.stdout).toSet()
    return commitsWithFiles(history.stdout)
        .filter { commit -> commit.drop(1).any { it in differing || it.removePrefix(FIRST_FILE_PREFIX) in differing } }
        .map { it.first() }
}

private fun commitsWithFiles(history: String): List<List<String>> {
    val commits = mutableListOf<MutableList<String>>()
    entries(history).forEach { entry ->
        if (COMMIT_ENTRY.matches(entry)) commits += mutableListOf(entry.drop(1)) else commits.lastOrNull()?.add(entry)
    }
    return commits
}

private fun upToDateTree(merge: CommandResult): String? =
    mergedTree(merge).takeIf { merge.exitCode in MERGE_WROTE_TREE && it.isNotEmpty() }

private fun entries(output: String): List<String> =
    output.split(ENTRY_END).filter { it.isNotEmpty() }

internal const val MERGE_CLEAN = 0
internal const val MERGE_CONFLICTS = 1
private const val ENTRY_END = '\u0000'
private const val FIRST_FILE_PREFIX = "\n"
private val CHANGED_FILES = listOf("-z", "--no-renames", "--ignore-submodules=none", "--name-only")
private val COMMIT_ENTRY = Regex("\u0001[0-9a-f]{40,64}")
private const val MAXIMUM_CANDIDATES = 50
private val MERGE_WROTE_TREE = setOf(MERGE_CLEAN, MERGE_CONFLICTS)
