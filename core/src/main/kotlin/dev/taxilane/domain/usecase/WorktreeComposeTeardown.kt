package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.ComposeProjectRegistry
import dev.taxilane.domain.io.ComposeProjectSource
import dev.taxilane.domain.io.ComposeRegistryEntry
import dev.taxilane.domain.model.ComposeDownReport
import dev.taxilane.domain.model.ComposeKeptReason
import dev.taxilane.domain.model.ComposeLeftoversReport
import dev.taxilane.domain.model.ComposeProject
import dev.taxilane.domain.model.KeptComposeProject
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.canonicalKey
import dev.taxilane.domain.model.isInsideDirectory
import dev.taxilane.domain.model.runSuspendCatching

data class ComposeTeardown(
    val down: ComposeDownReport? = null,
    val unavailable: String? = null,
    val resources: ComposeLeftoversReport? = null,
)

internal fun worktreePathsOf(config: ProjectConfig, executor: ShellCommandExecutor): suspend () -> List<String> =
    { ListWorktreesUseCase(config, executor)().getOrThrow().map { it.path } }

class WorktreeComposeTeardown(
    private val config: ProjectConfig,
    private val composeProjects: ComposeProjectSource?,
    private val composeRegistry: ComposeProjectRegistry?,
    private val remainingWorktrees: suspend () -> List<String>,
) {

    suspend operator fun invoke(removedPaths: List<String>, removeVolumes: Boolean): ComposeTeardown? {
        val source = composeProjects ?: return null
        if (removedPaths.isEmpty()) return null
        return runSuspendCatching {
            val plan = planFor(removedPaths)
            recorded(Unit) { it.forget(config.baseRepositoryPath, plan.forgotten) }
            val projects = source.list()
            val startedElsewhere = projects.filter { it.name in plan.takeDown && plan.startedByAnotherWorktree(it) }
                .map { KeptComposeProject(it.name, ComposeKeptReason.ANOTHER_WORKTREE) }
            val takeDown = plan.takeDown - startedElsewhere.map { it.name }.toSet()
            val down = TakeDownComposeProjectsUseCase(source)(projects.map { it.name }.filter { it in takeDown })
            val resources = source.listResources()
            val present = projects.map { it.name }.toSet() + resources.map { it.project }
            ComposeTeardown(
                down = down.copy(kept = plan.kept.filter { it.name in present } + startedElsewhere),
                resources = RemoveComposeLeftoversUseCase(source, composeRegistry)(
                    resources.filter { it.project in takeDown },
                    removeVolumes,
                    config.baseRepositoryPath,
                ),
            )
        }.getOrElse { ComposeTeardown(unavailable = (it as? WorktreeError.DockerUnavailable)?.reason ?: it.message.orEmpty()) }
    }

    private suspend fun planFor(removedPaths: List<String>): Plan {
        val repository = config.baseRepositoryPath
        val removed = removedPaths.map(::canonicalKey).toSet()
        val (ofRemoved, ofOthers) = recorded(emptyList()) { it.entries(repository) }.partition { canonicalKey(it.worktreePath) in removed }
        val remaining = runSuspendCatching { remainingWorktrees().associateBy(::canonicalKey) - removed }.getOrNull()
        val usedHere = ofOthers.filter { remaining == null || canonicalKey(it.worktreePath) in remaining }.map { it.project }.toSet() +
            remaining.orEmpty().values.map { worktreeComposeProjectName(repository, it) }
        val elsewhere = recorded(emptySet()) { it.recordedElsewhere(repository) }
        val names = removedPaths.map { worktreeComposeProjectName(repository, it) }.toSet() + ofRemoved.map { it.project }
        val kept = names.mapNotNull { name -> reasonToKeep(name, usedHere, elsewhere)?.let { KeptComposeProject(name, it) } }
        val keptNames = kept.map { it.name }.toSet()
        return Plan(names - keptNames, kept, ofRemoved.filter { it.project in keptNames }.toSet(), removed, remaining.orEmpty().keys)
    }

    private fun reasonToKeep(name: String, usedHere: Set<String>, elsewhere: Set<String>): ComposeKeptReason? = when (name) {
        in usedHere -> ComposeKeptReason.ANOTHER_WORKTREE
        in elsewhere -> ComposeKeptReason.ANOTHER_REPOSITORY
        else -> null
    }

    private suspend fun <T : Any> recorded(fallback: T, read: (ComposeProjectRegistry) -> T): T =
        composeRegistry?.let { runSuspendCatching { read(it) }.getOrNull() } ?: fallback

    private data class Plan(
        val takeDown: Set<String>,
        val kept: List<KeptComposeProject>,
        val forgotten: Set<ComposeRegistryEntry>,
        val removed: Set<String>,
        val remaining: Set<String>,
    ) {
        fun startedByAnotherWorktree(project: ComposeProject): Boolean = project.configFiles.map(::canonicalKey).any { file ->
            val owner = (removed + remaining).filter { isInsideDirectory(file, it) }.maxByOrNull { it.length }
            owner != null && owner !in removed
        }
    }
}
