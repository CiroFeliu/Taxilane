package dev.taxilane.cli

import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.runSuspendCatching
import dev.taxilane.domain.usecase.AgentDetection
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.JsonObject
import kotlin.time.TimeSource

internal const val DEFAULT_WATCH_INTERVAL_SECONDS = 5

internal class WatchedRepository(val project: Project?, val config: ProjectConfig) {
    val git = WatchedRead<Result<GitRead>> { it.getOrNull()?.isComplete == true }
}

internal class StatusWatchCommand(
    private val reader: RepositoryStatusReader,
    private val fileManager: FileManager,
    private val output: WatchOutput,
    private val clock: TimeSource,
) {
    private var detection = AgentDetection.NONE

    suspend fun run(repositories: List<WatchedRepository>, intervalSeconds: Int): Int {
        val documents = repositories.map { it to output.Document() }
        return output.repeat(intervalSeconds) { check(documents) }
    }

    private suspend fun check(documents: List<Pair<WatchedRepository, WatchOutput.Document>>) = coroutineScope {
        val machineRead = async { reader.readMachine(documents.map { it.first.config.baseRepositoryPath }) }
        val permits = Semaphore(RepositoryStatusReader.MAX_CONCURRENT_STATUS_READS)
        val gitReads = documents.map { (repository, _) -> async { refresh(repository, permits) } }.awaitAll()
        val readable = documents.zip(gitReads).mapNotNull { (watched, git) -> git.getOrNull()?.let { watched.first.config to it.worktrees } }
        detection = reader.detectAgents(readable, detection)
        val machine = machineRead.await()
        documents.zip(gitReads).forEach { (watched, git) ->
            val (repository, document) = watched
            val read = git.fold({ runSuspendCatching { reader.assemble(repository.config, it, detection.agents, machine) } }, { Result.failure(it) })
            document.print(documentOf(repository.project, read))
        }
    }

    private fun documentOf(project: Project?, read: Result<RepositoryStatus>): JsonObject =
        if (project == null) read.getOrThrow().let { statusJson(it.repository, it.mainBranch, it.entries) } else projectStatusJson(project, read)

    private suspend fun refresh(repository: WatchedRepository, permits: Semaphore): Result<GitRead> =
        repository.git.refresh(gitFingerprint(repository.config, fileManager), clock) {
            permits.withPermit { reader.listWorktrees(repository.config) }
                .fold({ runSuspendCatching { reader.readGit(repository.config, it, permits) } }, { Result.failure(it) })
        }
}
