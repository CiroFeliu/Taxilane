package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.HerdrAppClient
import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.GroupRunnerOpening
import dev.taxilane.domain.model.HerdrAppError
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RunnerOpening
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeGroup
import dev.taxilane.domain.model.groupMemberSessionName
import dev.taxilane.domain.model.multirepoSessionName
import dev.taxilane.domain.model.normalizePath
import dev.taxilane.domain.model.projectDefaultsFor
import dev.taxilane.domain.model.runSuspendCatching
import dev.taxilane.domain.model.worktreeSessionName

class OpenWorktreeInHerdrAppUseCase(
    private val config: ProjectConfig,
    private val resolveEnvironment: ResolveWorktreeEnvironmentUseCase,
    private val launcher: HerdrAppAgentLauncher,
) {
    suspend operator fun invoke(
        worktree: Worktree,
        agent: AgentLaunchConfig = config.agentLaunchConfig,
        sessionName: String = worktreeSessionName(projectDefaultsFor(config.baseRepositoryPath).name, worktree),
        newSession: Boolean = false,
        terminal: String? = null,
    ): Result<RunnerOpening> = runSuspendCatching {
        launcher.ensureWindow()
        val folder = worktree.path
        val exact = normalizePath(folder) == normalizePath(config.baseRepositoryPath)
        val terminals = launcher.terminalsIn(folder, exact)
        if (!newSession) launcher.useLiveAgent(terminals, folder, sessionName, terminal)?.let { return@runSuspendCatching it }
        val variables = resolveEnvironment(config.baseRepositoryPath, folder).getOrThrow().variables
        val space = launcher.spaceOf(terminals, folder, exact)
        launcher.start(folder, space, folderName(folder), agent.resolvedCommand(), agent.displayName, sessionName, variables)
    }
}

class OpenGroupInHerdrAppUseCase(
    private val app: HerdrAppClient,
    private val resolveEnvironment: ResolveWorktreeEnvironmentUseCase,
    private val launcher: HerdrAppAgentLauncher,
) {
    suspend operator fun invoke(group: WorktreeGroup): Result<List<GroupRunnerOpening>> {
        val failure = if (app.isInstalled()) launcher.closedFailure() else HerdrAppError.NotInstalled
        if (failure != null) return Result.failure(failure)
        return Result.success(
            group.worktrees.map { member ->
                val open = OpenWorktreeInHerdrAppUseCase(member.config, resolveEnvironment, launcher)
                val opening = open(member.worktree, member.config.agentLaunchConfig, groupMemberSessionName(member.alias, group.title))
                GroupRunnerOpening(member.alias, member.worktree.path, opening)
            },
        )
    }
}

class OpenMultirepoAgentInHerdrAppUseCase(private val launcher: HerdrAppAgentLauncher) {

    suspend operator fun invoke(multirepo: Multirepo): Result<RunnerOpening> = runSuspendCatching {
        launcher.ensureWindow()
        val folder = multirepo.folder
        val sessionName = multirepoSessionName(multirepo)
        val terminals = launcher.terminalsIn(folder, exact = true)
        launcher.useLiveAgent(terminals, folder, sessionName)
            ?: launcher.start(
                folder,
                launcher.spaceOf(terminals, folder, exact = true),
                folderName(folder),
                multirepo.agent.resolvedCommand(),
                multirepo.agent.displayName,
                sessionName,
            )
    }
}

private fun folderName(path: String): String = normalizePath(path).substringAfterLast('/')
