package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.AndroidSdk
import dev.taxilane.domain.io.RepositoryProvisioningSource
import dev.taxilane.domain.model.AvdFailure
import dev.taxilane.domain.model.AvdProblem
import dev.taxilane.domain.model.EMULATOR_PORT_KEY
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.emulatorSerial
import dev.taxilane.domain.model.runSuspendCatching

data class PendingAvdDeletion(val names: List<String> = emptyList(), val serial: String? = null, val failure: WorktreeError? = null)

data class AvdDeletion(
    val deleted: List<String> = emptyList(),
    val failures: List<WorktreeError> = emptyList(),
    val stoppedEmulators: List<String> = emptyList(),
) {
    operator fun plus(other: AvdDeletion) =
        AvdDeletion(deleted + other.deleted, failures + other.failures, stoppedEmulators + other.stoppedEmulators)
}

fun Iterable<AvdDeletion>.total(): AvdDeletion = fold(AvdDeletion(), AvdDeletion::plus)

class WorktreeAvdRemoval(
    private val provisioningSource: RepositoryProvisioningSource,
    private val sdk: AndroidSdk,
    private val resolveEnvironment: ResolveWorktreeEnvironmentUseCase,
    private val shutDown: EmulatorShutdown,
) {

    fun avdsOf(config: ProjectConfig, worktreePath: String): List<String> =
        if (provisioningSource.read(config.baseRepositoryPath).providers.emulator == null) emptyList() else sdk.worktreeAvds(worktreePath)

    suspend fun beforeRemoving(config: ProjectConfig, worktreePath: String): PendingAvdDeletion =
        runSuspendCatching { avdsOf(config, worktreePath) }.fold(
            onSuccess = { names -> PendingAvdDeletion(names, names.takeIf { it.isNotEmpty() }?.let { serialOf(config, worktreePath) }) },
            onFailure = { error ->
                PendingAvdDeletion(failure = error as? WorktreeError ?: AvdFailure(AvdProblem.ListFailed(worktreePath, error.toString())))
            },
        )

    suspend fun delete(config: ProjectConfig, pending: PendingAvdDeletion): AvdDeletion {
        pending.failure?.let { return AvdDeletion(failures = listOf(it)) }
        if (pending.names.isEmpty()) return AvdDeletion()
        val exit = pending.serial?.let { shutDown(config, it) }
        if (exit is EmulatorExit.Failed) return AvdDeletion(failures = listOf(exit.error))
        val stopped = listOfNotNull(pending.serial.takeIf { exit == EmulatorExit.Stopped })
        return pending.names.map { sdk.tryDelete(it) }.total() + AvdDeletion(stoppedEmulators = stopped)
    }

    private suspend fun serialOf(config: ProjectConfig, worktreePath: String): String? {
        val environment = resolveEnvironment(config.baseRepositoryPath, worktreePath, reserve = false).getOrNull() ?: return null
        return environment.ports[EMULATOR_PORT_KEY]?.let(::emulatorSerial)
    }
}

internal fun AndroidSdk.tryDelete(name: String): AvdDeletion =
    try {
        deleteAvd(name)
        AvdDeletion(deleted = listOf(name))
    } catch (error: WorktreeError) {
        AvdDeletion(failures = listOf(error))
    }
