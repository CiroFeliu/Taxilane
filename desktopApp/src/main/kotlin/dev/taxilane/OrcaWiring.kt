package dev.taxilane

import dev.taxilane.domain.io.OrcaClient
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.usecase.OpenWorktreeInOrcaUseCase
import dev.taxilane.domain.usecase.OrcaAgentLauncher
import dev.taxilane.engine.TaxilaneEngine

internal fun openWorktreeInOrca(config: ProjectConfig, engine: TaxilaneEngine, orca: OrcaClient, launcher: OrcaAgentLauncher) = OpenWorktreeInOrcaUseCase(
    config,
    orca,
    engine.resolveEnvironment,
    launcher,
    runningEmulator = { path -> engine.readEmulatorStates.runningSerial(config, path) },
    runningSimulator = { path -> engine.readSimulatorStates.runningUdid(config, path) },
)
