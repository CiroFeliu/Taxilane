package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.ProjectConfig

class OrcaDeviceLookups(
    val runningEmulator: suspend (ProjectConfig, String) -> String?,
    val runningSimulator: suspend (ProjectConfig, String) -> String?,
    val heldPhysicalDevice: suspend (String) -> String?,
)
