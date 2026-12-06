package dev.taxilane.cli

import dev.taxilane.domain.model.OriginComparison
import dev.taxilane.domain.model.OriginRelation

internal fun originComparisonNote(comparison: OriginComparison): String {
    val branch = comparison.branch
    val origin = comparison.originRef
    return when (comparison.relation) {
        OriginRelation.BEHIND -> "$branch is behind $origin; branched from $origin"
        OriginRelation.AHEAD -> "$branch has commits not on $origin; branched from the local $branch"
        OriginRelation.DIVERGED -> "$branch has diverged from $origin; branched from the local $branch, without $origin's new commits (use --from $origin to start from it)"
    }
}

internal fun startLabel(comparison: OriginComparison?, from: String?): String? =
    if (comparison?.relation == OriginRelation.BEHIND) comparison.originRef else from
