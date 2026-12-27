package dev.taxilane

import dev.taxilane.domain.model.OwnedAvd
import dev.taxilane.domain.model.ReleaseRecord
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeEmulator
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.usecase.AvdDeletion
import dev.taxilane.domain.usecase.DeviceStart

data class EmulatorUseCases(
    val declared: suspend () -> Boolean,
    val readStates: suspend (List<Worktree>) -> Result<Map<String, WorktreeEmulator>>,
    val start: suspend (String) -> Result<DeviceStart<WorktreeEmulator>>,
    val stop: suspend (String) -> Result<WorktreeEmulator?>,
    val stopSerials: suspend (List<String>) -> Result<List<WorktreeEmulator>>,
    val orphans: suspend () -> Result<List<OwnedAvd>> = { Result.success(emptyList()) },
    val deleteOrphans: suspend ((OwnedAvd) -> Boolean) -> AvdDeletion = { AvdDeletion() },
    val readRelease: suspend (String) -> ReleaseRecord? = { null },
) {
    companion object {
        val NONE = EmulatorUseCases(
            declared = { false },
            readStates = { Result.success(emptyMap()) },
            start = { Result.failure(WorktreeError.EmulatorProviderNotDeclared) },
            stop = { Result.success(null) },
            stopSerials = { Result.success(emptyList()) },
        )
    }
}
