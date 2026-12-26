package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.model.MergeForecast
import dev.taxilane.domain.model.OverlapPair
import dev.taxilane.domain.model.OverlapWorktree
import dev.taxilane.domain.model.OverlappingFile
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.runSuspendCatching
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private typealias WorktreePair = Pair<OverlapWorktree, OverlapWorktree>

internal class OverlapMergeForecaster(
    private val repositoryPath: String,
    private val executor: ShellCommandExecutor,
    private val fileManager: FileManager,
) {
    suspend operator fun invoke(sharedFiles: Map<String, List<OverlapWorktree>>, targetPath: String?): List<OverlappingFile> {
        if (sharedFiles.isEmpty()) return emptyList()
        val pairsByFile = sharedFiles.mapValues { (_, worktrees) -> pairsOf(worktrees, targetPath) }
        val filesByPair = pairsByFile.flatMap { (path, pairs) -> pairs.map { it to path } }
            .groupBy({ it.first }, { it.second })
            .mapValues { it.value.toSet() }
        val forecasts = forecastPairs(filesByPair)
        return sharedFiles.map { (path, worktrees) ->
            val pairs = pairsByFile.getValue(path).map { OverlapPair(it.first, it.second, forecasts.getValue(it).getValue(path)) }
            OverlappingFile(path, worktrees, pairs)
        }
    }

    private fun pairsOf(worktrees: List<OverlapWorktree>, targetPath: String?): List<WorktreePair> =
        worktrees.indices.flatMap { index -> worktrees.drop(index + 1).map { worktrees[index] to it } }
            .filter { (first, second) -> targetPath == null || first.path == targetPath || second.path == targetPath }

    private suspend fun forecastPairs(filesByPair: Map<WorktreePair, Set<String>>): Map<WorktreePair, Map<String, MergeForecast>> =
        runSuspendCatching {
            when (val obstacle = gitObstacle()) {
                null -> mergeInTemporaryRepository(filesByPair)
                else -> filesByPair.mapValues { (_, files) -> files.associateWith { obstacle } }
            }
        }.getOrElse { error -> filesByPair.mapValues { (_, files) -> files.associateWith { failed(error) } } }

    private suspend fun gitObstacle(): MergeForecast.Unknown? {
        val result = executor.executeWithin(listOf("git", "--version"), CommandTimeouts.GIT_READ, repositoryPath)
        val version = CheckInstallationUseCase.gitVersion(result.stdout)
        return when {
            !result.isSuccess -> MergeForecast.Failed(failureDetail(result))
            version == null -> MergeForecast.Failed("can't read Git's version from '${result.stdout.trim()}'")
            CheckInstallationUseCase.isAtLeast(version, MINIMUM_GIT) -> null
            else -> MergeForecast.GitTooOld(MINIMUM_GIT)
        }
    }

    private suspend fun mergeInTemporaryRepository(
        filesByPair: Map<WorktreePair, Set<String>>,
    ): Map<WorktreePair, Map<String, MergeForecast>> {
        val folder = fileManager.createTemporaryDirectory(FOLDER_PREFIX)
        return try {
            mergeAll(TemporaryMergeRepository(folder, executor, fileManager).apply { create(repositoryPath) }, filesByPair)
        } finally {
            fileManager.deleteIfPossible(folder)
        }
    }

    private suspend fun mergeAll(
        repository: TemporaryMergeRepository,
        filesByPair: Map<WorktreePair, Set<String>>,
    ): Map<WorktreePair, Map<String, MergeForecast>> = coroutineScope {
        val permits = Semaphore(MAX_CONCURRENT_MERGES)
        val attributes = MergeAttributes(repositoryPath, executor)
        val defaultDriver = attributes.defaultDriver()
        val worktrees = filesByPair.keys.flatMap { it.toList() }.distinct()
        val sides = worktrees.mapIndexed { index, worktree ->
            val files = filesByPair.filterKeys { worktree in it.toList() }.values.flatten().distinct()
            async {
                permits.withPermit {
                    runSuspendCatching {
                        MergeSide(repository.commitOf(worktree.path, index), attributes.driversOf(worktree.path, files, defaultDriver))
                    }
                }
            }
        }.awaitAll()
        val sideOf = worktrees.zip(sides).toMap()
        filesByPair.map { (pair, files) ->
            async {
                permits.withPermit {
                    pair to runSuspendCatching {
                        forecast(repository, sideOf.getValue(pair.first).getOrThrow(), sideOf.getValue(pair.second).getOrThrow(), files)
                    }.getOrElse { error -> files.associateWith { failed(error) } }
                }
            }
        }.awaitAll().toMap()
    }

    private suspend fun forecast(
        repository: TemporaryMergeRepository,
        first: MergeSide,
        second: MergeSide,
        files: Set<String>,
    ): Map<String, MergeForecast> {
        val merge = repository.merge(first.commit, second.commit)
        val conflictsElsewhere = (merge.conflicts - files.map(::entryName).toSet()).isNotEmpty()
        return files.associateWith { path ->
            forecastOf(merge, entryName(path), setOf(first.drivers.getValue(path), second.drivers.getValue(path)), conflictsElsewhere)
        }
    }

    private fun forecastOf(merge: TemporaryMerge, path: String, drivers: Set<String>, conflictsElsewhere: Boolean): MergeForecast {
        val custom = drivers.firstOrNull { it != TEXT_DRIVER && it != BINARY_DRIVER }
        val usesDriver = merge.changedDifferently(path) && drivers != setOf(TEXT_DRIVER)
        return when {
            usesDriver && custom != null -> MergeForecast.MergeDriver(custom)
            usesDriver || path in merge.conflicts -> MergeForecast.Conflict
            merge.missingOnOneSide(path) && drivers != setOf(TEXT_DRIVER) -> MergeForecast.MovedOnOneSide
            merge.missing(path) && conflictsElsewhere -> MergeForecast.MovedOnOneSide
            else -> MergeForecast.Clean
        }
    }

    private fun entryName(path: String): String = path.removeSuffix("/")

    private fun failed(error: Throwable): MergeForecast = MergeForecast.Failed(
        if (error is WorktreeError.GitCommandFailed) failureDetail(error.errorOutput, error.exitCode) else error.message ?: error.toString(),
    )

    private class MergeSide(val commit: String, val drivers: Map<String, String>)

    private companion object {
        const val MINIMUM_GIT = "2.38"
        const val FOLDER_PREFIX = "taxilane-overlap"
        const val MAX_CONCURRENT_MERGES = 8
    }
}
