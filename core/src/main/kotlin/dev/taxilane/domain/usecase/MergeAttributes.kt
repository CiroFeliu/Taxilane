package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor

internal const val TEXT_DRIVER = "text"
internal const val BINARY_DRIVER = "binary"

internal class MergeAttributes(private val repositoryPath: String, private val executor: ShellCommandExecutor) {

    suspend fun defaultDriver(): String {
        val command = listOf("git", "config", "--get", "merge.default")
        return executor.executeWithin(command, CommandTimeouts.GIT_READ, repositoryPath).stdout.trim().ifEmpty { TEXT_DRIVER }
    }

    suspend fun driversOf(worktreePath: String, files: List<String>, defaultDriver: String): Map<String, String> =
        files.chunked(MAX_PATHS_PER_COMMAND).flatMap { paths ->
            val command = listOf("git", "check-attr", "-z", "merge", "--") + paths
            val attributes = nulSeparated(executor.gitOutput(command, worktreePath)).chunked(FIELDS_PER_PATH) { it.last() }
            paths.zip(attributes) { path, attribute -> path to driver(attribute, defaultDriver) }
        }.toMap()

    private fun driver(attribute: String, defaultDriver: String): String = when (attribute) {
        "unspecified" -> defaultDriver
        "set" -> TEXT_DRIVER
        "unset" -> BINARY_DRIVER
        else -> attribute
    }

    private companion object {
        const val MAX_PATHS_PER_COMMAND = 100
        const val FIELDS_PER_PATH = 3
    }
}
