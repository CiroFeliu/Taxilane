package dev.taxilane

import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.WorktreeSimulator
import dev.taxilane.domain.usecase.DeviceStart
import dev.taxilane.domain.usecase.FocusOrcaTerminalUseCase
import dev.taxilane.domain.usecase.OrcaAgentRunner
import dev.taxilane.engine.TaxilaneEngine
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun orcaUseCases(config: ProjectConfig, engine: TaxilaneEngine, runner: OrcaAgentRunner, io: CoroutineDispatcher = Dispatchers.IO) = OrcaUseCases(
    open = { worktree, agent -> runner.open(config, worktree, agent, newSession = false) },
    withTerminals = { paths -> withContext(io) { engine.closeOrcaTerminals.withTerminals(paths) } },
    origins = engine.orcaReader::origins,
    ports = engine.orcaReader::ports,
    focus = FocusOrcaTerminalUseCase(engine.ports.orca)::invoke,
)

internal suspend fun TaxilaneEngine.startSimulatorShownInOrca(config: ProjectConfig, worktreePath: String): Result<DeviceStart<WorktreeSimulator>> =
    startSimulator(config, worktreePath).onSuccess {
        showEmulatorInOrca(worktreePath, it.device.udid) { hasDeviceBesideSimulator(config, worktreePath) }
    }
