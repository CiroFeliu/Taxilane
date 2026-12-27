package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.runSuspendCatching

class HasDeviceBesideSimulatorUseCase(
    private val runningEmulator: suspend (ProjectConfig, String) -> String?,
    private val heldPhysicalDevice: suspend (String) -> String?,
) {
    suspend operator fun invoke(config: ProjectConfig, worktreePath: String): Boolean =
        isPresent { runningEmulator(config, worktreePath) } || isPresent { heldPhysicalDevice(worktreePath) }

    private suspend fun isPresent(lookup: suspend () -> String?): Boolean = runSuspendCatching { lookup() }.getOrNull() != null
}
