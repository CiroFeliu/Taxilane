package dev.taxilane.domain.model

enum class OriginRelation { BEHIND, AHEAD, DIVERGED }

data class OriginComparison(val branch: String, val originRef: String, val relation: OriginRelation)

data class FetchedStartPoint(val commit: String, val comparison: OriginComparison? = null)
