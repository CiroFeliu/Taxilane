package dev.taxilane.domain

import dev.taxilane.domain.io.GitHubClient
import dev.taxilane.domain.model.MergedPullRequest

class FakeGitHubClient(
    private val pullRequests: Map<String, Int> = emptyMap(),
    private val issues: Set<Int> = emptySet(),
    var merged: suspend (String) -> List<MergedPullRequest>? = { emptyList() },
) : GitHubClient {

    val pullRequestLookups = mutableListOf<Pair<String, String>>()
    val issueLookups = mutableListOf<Pair<String, Int>>()
    val mergedLookups = mutableListOf<Pair<String, String>>()

    override suspend fun pullRequestFor(directory: String, branch: String): Int? {
        pullRequestLookups += directory to branch
        return pullRequests[branch]
    }

    override suspend fun issueExists(directory: String, number: Int): Boolean {
        issueLookups += directory to number
        return number in issues
    }

    override suspend fun mergedPullRequests(directory: String, branch: String): List<MergedPullRequest>? {
        mergedLookups += directory to branch
        return merged(branch)
    }
}
