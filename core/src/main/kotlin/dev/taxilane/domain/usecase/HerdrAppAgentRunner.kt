package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.AgentRunner
import dev.taxilane.domain.io.HerdrAppClient
import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.GroupRunnerOpening
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.RunnerOpening
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeGroup

class HerdrAppAgentRunner(
    private val app: HerdrAppClient,
    private val resolveEnvironment: ResolveWorktreeEnvironmentUseCase,
    private val launcher: HerdrAppAgentLauncher = HerdrAppAgentLauncher(app),
) : AgentRunner {

    override val id: RunnerId = RunnerId.HERDR_APP

    override fun isInstalled(): Boolean = app.isInstalled()

    suspend fun open(
        config: ProjectConfig,
        worktree: Worktree,
        agent: AgentLaunchConfig,
        newSession: Boolean,
        terminal: String?,
    ): Result<RunnerOpening> =
        OpenWorktreeInHerdrAppUseCase(config, resolveEnvironment, launcher)(worktree, agent, newSession = newSession, terminal = terminal)

    override suspend fun openWorktree(config: ProjectConfig, worktree: Worktree, agent: AgentLaunchConfig, newSession: Boolean): Result<RunnerOpening> =
        open(config, worktree, agent, newSession, terminal = null)

    override suspend fun openGroup(group: WorktreeGroup): Result<List<GroupRunnerOpening>> =
        OpenGroupInHerdrAppUseCase(app, resolveEnvironment, launcher)(group)

    override suspend fun openMultirepoAgent(multirepo: Multirepo): Result<RunnerOpening> =
        OpenMultirepoAgentInHerdrAppUseCase(launcher)(multirepo)
}
