package dev.taxilane.domain.model

data class OverlapWorktree(val path: String, val branch: String?, val base: String)

data class OverlappingFile(val path: String, val worktrees: List<OverlapWorktree>, val pairs: List<OverlapPair>) {
    val merge: MergeForecast
        get() {
            val forecasts = pairs.map { it.merge }
            return forecasts.firstOrNull { it is MergeForecast.Conflict }
                ?: forecasts.firstOrNull { it is MergeForecast.Unknown }
                ?: MergeForecast.Clean
        }
}

data class OverlapPair(val first: OverlapWorktree, val second: OverlapWorktree, val merge: MergeForecast)

sealed interface MergeForecast {
    data object Clean : MergeForecast
    data object Conflict : MergeForecast

    sealed interface Unknown : MergeForecast
    data class GitTooOld(val minimum: String) : Unknown
    data class MergeDriver(val name: String) : Unknown
    data object MovedOnOneSide : Unknown
    data class Failed(val detail: String) : Unknown
}

enum class OverlapSkipReason { PRUNABLE, NO_BASE, READ_FAILED }

data class SkippedWorktree(
    val path: String,
    val branch: String?,
    val reason: OverlapSkipReason,
    val detail: String? = null,
)

data class WorktreeOverlap(
    val files: List<OverlappingFile>,
    val skipped: List<SkippedWorktree>,
)
