package dev.taxilane.cli

import dev.taxilane.domain.model.MergeForecast
import dev.taxilane.domain.model.OverlapPair
import dev.taxilane.domain.model.OverlapWorktree
import dev.taxilane.domain.model.OverlappingFile
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

internal fun mergeLines(file: OverlappingFile): List<String> =
    file.pairs.mapNotNull(::pairLine).ifEmpty { listOf("merges cleanly") }

private fun pairLine(pair: OverlapPair): String? {
    val names = "${pairName(pair.first)} and ${pairName(pair.second)}"
    return when (val merge = pair.merge) {
        MergeForecast.Clean -> null
        MergeForecast.Conflict -> "would conflict: $names"
        is MergeForecast.Unknown -> "can't tell if it would conflict: $names: ${unknownSentence(merge)}"
    }
}

private fun pairName(worktree: OverlapWorktree): String = worktree.branch ?: worktree.path

private fun unknownSentence(merge: MergeForecast.Unknown): String = when (merge) {
    is MergeForecast.GitTooOld -> "it needs Git ${merge.minimum} or later"
    is MergeForecast.MergeDriver -> "the merge driver '${merge.name}' decides"
    MergeForecast.MovedOnOneSide -> "one of them moved or deleted it"
    is MergeForecast.Failed -> merge.detail
}

private fun unknownLabel(merge: MergeForecast.Unknown): String = when (merge) {
    is MergeForecast.GitTooOld -> "git-too-old"
    is MergeForecast.MergeDriver -> "merge-driver"
    MergeForecast.MovedOnOneSide -> "moved-or-deleted"
    is MergeForecast.Failed -> "check-failed"
}

private fun unknownDetail(merge: MergeForecast.Unknown): String? = when (merge) {
    is MergeForecast.GitTooOld -> merge.minimum
    is MergeForecast.MergeDriver -> merge.name
    MergeForecast.MovedOnOneSide -> null
    is MergeForecast.Failed -> merge.detail
}

internal fun mergeName(merge: MergeForecast): String = when (merge) {
    MergeForecast.Clean -> "clean"
    MergeForecast.Conflict -> "conflict"
    is MergeForecast.Unknown -> "unknown"
}

internal fun pairJson(pair: OverlapPair): JsonObject = buildJsonObject {
    putJsonArray("worktrees") {
        add(pair.first.path)
        add(pair.second.path)
    }
    put("merge", mergeName(pair.merge))
    val unknown = pair.merge as? MergeForecast.Unknown
    put("reason", unknown?.let(::unknownLabel))
    put("detail", unknown?.let(::unknownDetail))
}
