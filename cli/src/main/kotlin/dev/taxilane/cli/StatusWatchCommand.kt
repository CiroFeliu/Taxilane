package dev.taxilane.cli

import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.runSuspendCatching
import dev.taxilane.domain.usecase.AgentDetection
import dev.taxilane.domain.usecase.ReadGitMetadataFingerprintUseCase
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.PrintStream

internal const val DEFAULT_WATCH_INTERVAL_SECONDS = 5

internal class WatchedRepository(val project: Project?, val config: ProjectConfig) {
    var fingerprint: List<Pair<String, Long>>? = null
    var readAt: Long = 0
    var git: Result<GitRead>? = null
    var lastLine: String? = null
}

internal class StatusWatchCommand(
    private val reader: RepositoryStatusReader,
    private val fileManager: FileManager,
    private val out: Appendable,
    private val now: () -> Long,
    private val pause: suspend (Long) -> Unit,
) {
    private var detection = AgentDetection.NONE

    suspend fun run(repositories: List<WatchedRepository>, intervalSeconds: Int): Int {
        while (true) {
            check(repositories)
            if ((out as? PrintStream)?.checkError() == true) return TaxilaneCli.EXIT_OK
            pause(intervalSeconds * MILLIS_PER_SECOND)
        }
    }

    private suspend fun check(repositories: List<WatchedRepository>) = coroutineScope {
        val machineRead = async { reader.readMachine() }
        val permits = Semaphore(RepositoryStatusReader.MAX_CONCURRENT_STATUS_READS)
        val gitReads = repositories.map { repository -> async { refresh(repository, permits) } }.awaitAll()
        val readable = repositories.zip(gitReads).mapNotNull { (repository, git) -> git.getOrNull()?.let { repository.config to it.worktrees } }
        detection = reader.detectAgents(readable, detection)
        val machine = machineRead.await()
        repositories.zip(gitReads).forEach { (repository, git) ->
            val read = git.fold({ runSuspendCatching { reader.assemble(repository.config, it, detection.agents, machine) } }, { Result.failure(it) })
            val line = lineOf(repository.project, read).compact()
            if (line != repository.lastLine) {
                out.append(line).append('\n')
                repository.lastLine = line
            }
        }
    }

    private fun lineOf(project: Project?, read: Result<RepositoryStatus>) =
        if (project == null) read.getOrThrow().let { statusJson(it.repository, it.mainBranch, it.entries) } else projectStatusJson(project, read)

    private suspend fun refresh(repository: WatchedRepository, permits: Semaphore): Result<GitRead> {
        val fingerprint = ReadGitMetadataFingerprintUseCase(repository.config, fileManager)().getOrElse { emptyList() }
        val previous = repository.git
        if (previous != null && repository.isFresh(fingerprint)) return previous
        repository.fingerprint = fingerprint
        repository.readAt = now()
        return permits.withPermit { reader.listWorktrees(repository.config) }
            .fold({ runSuspendCatching { reader.readGit(repository.config, it, permits) } }, { Result.failure(it) })
            .also { repository.git = it }
    }

    private fun WatchedRepository.isFresh(current: List<Pair<String, Long>>): Boolean =
        current.isNotEmpty() && current == fingerprint && now() - readAt < FULL_READ_MILLIS

    private companion object {
        const val MILLIS_PER_SECOND = 1_000L
        const val FULL_READ_MILLIS = 60_000L
    }
}
