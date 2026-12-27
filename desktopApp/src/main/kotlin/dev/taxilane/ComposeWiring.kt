package dev.taxilane

import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeComposeState
import dev.taxilane.domain.usecase.COMPOSE_PROJECT_NAME
import dev.taxilane.domain.usecase.worktreeComposeProjectName
import dev.taxilane.engine.TaxilaneEngine
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal suspend fun composeProjectNameOf(engine: TaxilaneEngine, config: ProjectConfig, worktreePath: String): String =
    engine.resolveEnvironment(config.baseRepositoryPath, worktreePath, reserve = false)
        .fold({ it.variables.toMap()[COMPOSE_PROJECT_NAME] }, { null })
        ?: worktreeComposeProjectName(config.baseRepositoryPath, worktreePath)

internal suspend fun readComposeStates(
    engine: TaxilaneEngine,
    config: ProjectConfig,
    worktrees: List<Worktree>,
    io: CoroutineDispatcher = Dispatchers.IO,
): Result<Map<String, WorktreeComposeState>> =
    withContext(io) {
        runCatching {
            val statuses = engine.ports.composeProjects.list().associate { it.name to it.status }
            worktrees.associate { worktree ->
                val project = composeProjectNameOf(engine, config, worktree.path)
                worktree.path to WorktreeComposeState(project, statuses[project])
            }
        }
    }
