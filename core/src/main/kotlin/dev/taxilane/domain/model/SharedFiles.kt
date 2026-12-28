package dev.taxilane.domain.model

data class SharedFile(val path: String, val merge: MergeForecast) {
    val conflicts: Boolean
        get() = merge == MergeForecast.Conflict
}

data class SharedWithWorktree(val other: OverlapWorktree, val files: List<SharedFile>)

fun WorktreeOverlap.sharedByWorktree(): Map<String, List<SharedWithWorktree>> =
    files.flatMap { file ->
        val merges = file.pairs.flatMap { listOf(Triple(it.first, it.second, it.merge), Triple(it.second, it.first, it.merge)) }
        merges.map { (worktree, other, merge) -> worktree.path to (other to SharedFile(file.path, merge)) }
    }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, shared) -> byOtherWorktree(shared) }

private fun byOtherWorktree(shared: List<Pair<OverlapWorktree, SharedFile>>): List<SharedWithWorktree> =
    shared.groupBy({ it.first }, { it.second })
        .map { (other, files) -> SharedWithWorktree(other, files.sortedWith(compareBy({ !it.conflicts }, { it.path }))) }
        .sortedWith(compareBy({ !it.files.first().conflicts }, { it.other.branch ?: it.other.path }))
