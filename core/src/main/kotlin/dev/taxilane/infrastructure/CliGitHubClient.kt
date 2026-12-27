package dev.taxilane.infrastructure

import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.GitHubClient
import dev.taxilane.domain.model.MergedPullRequest
import dev.taxilane.domain.model.isObjectId
import dev.taxilane.domain.model.runSuspendCatching
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

class CliGitHubClient(
    private val executor: ShellCommandExecutor,
    private val findExecutable: (String) -> String?,
) : GitHubClient {

    override suspend fun pullRequestFor(directory: String, branch: String): Int? {
        val output = run(directory, listOf("pr", "list", "--head", branch, "--state", "all", "--limit", "1", "--json", "number"))
        return ((output as? JsonArray)?.firstOrNull() as? JsonObject)?.number()
    }

    override suspend fun issueExists(directory: String, number: Int): Boolean {
        val output = run(directory, listOf("issue", "view", number.toString(), "--json", "number"))
        return (output as? JsonObject)?.number() == number
    }

    override suspend fun mergedPullRequests(directory: String, branch: String): List<MergedPullRequest>? {
        val output = run(
            directory,
            listOf("pr", "list", "--head", branch, "--state", "merged", "--limit", "10", "--json", "headRefOid,commits,mergeCommit"),
        )
        return (output as? JsonArray)?.mapNotNull { (it as? JsonObject)?.mergedPullRequest() }
    }

    private fun JsonObject.mergedPullRequest(): MergedPullRequest? {
        val mergeCommit = (this["mergeCommit"] as? JsonObject)?.objectId("oid") ?: return null
        val listed = (this["commits"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.objectId("oid") }
        return MergedPullRequest(listed.toSet() + setOfNotNull(objectId("headRefOid")), mergeCommit)
    }

    private fun JsonObject.objectId(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf(::isObjectId)

    private suspend fun run(directory: String, arguments: List<String>): JsonElement? {
        val executable = findExecutable(GH) ?: return null
        val result = try {
            executor.executeWithin(listOf(executable) + arguments, CommandTimeouts.LISTING, directory)
        } catch (error: CommandExecutionException) {
            return null
        }
        if (!result.isSuccess) return null
        return runSuspendCatching { Json.parseToJsonElement(result.stdout) }.getOrNull()
    }

    private fun JsonObject.number(): Int? = (this["number"] as? JsonPrimitive)?.intOrNull

    private companion object {
        const val GH = "gh"
    }
}
