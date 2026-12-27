package dev.taxilane.domain.io

import dev.taxilane.domain.model.MergedPullRequest

interface GitHubClient {

    suspend fun pullRequestFor(directory: String, branch: String): Int?

    suspend fun issueExists(directory: String, number: Int): Boolean

    suspend fun mergedPullRequests(directory: String, branch: String): List<MergedPullRequest>?

    companion object {
        val NONE = object : GitHubClient {
            override suspend fun pullRequestFor(directory: String, branch: String): Int? = null

            override suspend fun issueExists(directory: String, number: Int): Boolean = false

            override suspend fun mergedPullRequests(directory: String, branch: String): List<MergedPullRequest>? = null
        }
    }
}
