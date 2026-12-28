package dev.taxilane.domain.model

data class MergedPullRequest(val commits: Set<String>, val mergeCommit: String)

private val OBJECT_ID = Regex("[0-9a-f]{40}|[0-9a-f]{64}")

fun isObjectId(text: String): Boolean = OBJECT_ID.matches(text)
