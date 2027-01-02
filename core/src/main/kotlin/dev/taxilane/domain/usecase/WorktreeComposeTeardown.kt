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
import dev.taxilane.domain.model.canonicalFileKey
import dev.taxilane.domain.model.canonicalKey
import dev.taxilane.domain.model.isInsideDirectory
import dev.taxilane.domain.model.normalizePath
import dev.taxilane.domain.model.pathExists
import dev.taxilane.domain.model.runSuspendCatching

data class ComposeTeardown(
    val down: ComposeDownReport? = null,
    val unavailable: String? = null,
    val resources: ComposeLeftoversReport? = null,
)

internal fun worktreePathsOf(config: ProjectConfig, executor: ShellCommandExecutor): suspend () -> List<String> =
    { ListWorktreesUseCase(config, executor)().getOrThrow().stillThere().map { it.path } }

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
            val projects = source.list()
            val startedElsewhere = projects.filter { it.name in plan.takeDown && plan.startedOutsideRemoved(it) }
            moveToOwners(plan, startedElsewhere)
            val keptForOwner = startedElsewhere.map { KeptComposeProject(it.name, ComposeKeptReason.ANOTHER_WORKTREE) }
            val takeDown = plan.takeDown - startedElsewhere.map { it.name }.toSet()
            val down = TakeDownComposeProjectsUseCase(source)(projects.map { it.name }.filter { it in takeDown })
            val resources = source.listResources()
            val present = projects.map { it.name }.toSet() + resources.map { it.project }
            val leftovers = RemoveComposeLeftoversUseCase(source, composeRegistry)(
                resources.filter { it.project in takeDown },
                removeVolumes,
                config.baseRepositoryPath,
            )
            val leftBehind = (leftovers.kept + leftovers.failures.map { it.resource }).map { it.project } + down.failures.map { it.name }
            val gone = takeDown - leftBehind.toSet()
            recorded(Unit) { it.forget(config.baseRepositoryPath, plan.ofRemoved.filter { entry -> entry.project in gone }.toSet()) }
            ComposeTeardown(down = down.copy(kept = plan.kept.filter { it.name in present } + keptForOwner), resources = leftovers)
        }.getOrElse { ComposeTeardown(unavailable = (it as? WorktreeError.DockerUnavailable)?.reason ?: it.message.orEmpty()) }
    }

    private suspend fun planFor(removedPaths: List<String>): Plan {
        val repository = config.baseRepositoryPath
        val removed = removedPaths.map(::canonicalKey).toSet()
        val (ofRemoved, ofOthers) = recorded(emptyList()) { it.entries(repository) }.partition { canonicalKey(it.worktreePath) in removed }
        val remaining = runSuspendCatching { remainingWorktrees().associateBy(::canonicalKey) - removed }.getOrNull()
        val usedHere = ofOthers.filter { remaining == null || canonicalKey(it.worktreePath) in remaining }.map { it.project }.toSet() +
            remaining.orEmpty().values.map { worktreeComposeProjectName(repository, it) }
        val (sharedHere, candidates) = ofRemoved.partition { it.project in usedHere }
        recorded(Unit) { it.forget(repository, sharedHere.toSet()) }
        val elsewhere = recordedOrNull { it.release(repository, candidates.toSet()) } ?: recorded(emptySet()) { it.recordedElsewhere(repository) }
        val names = removedPaths.map { worktreeComposeProjectName(repository, it) }.toSet() + ofRemoved.map { it.project }
        val kept = names.mapNotNull { name -> reasonToKeep(name, usedHere, elsewhere)?.let { KeptComposeProject(name, it) } }
        return Plan(names - kept.map { it.name }.toSet(), kept, candidates.filter { it.project !in elsewhere }, removed, remaining)
    }

    private fun reasonToKeep(name: String, usedHere: Set<String>, elsewhere: Set<String>): ComposeKeptReason? = when (name) {
        in usedHere -> ComposeKeptReason.ANOTHER_WORKTREE
        in elsewhere -> ComposeKeptReason.ANOTHER_REPOSITORY
        else -> null
    }

    private suspend fun moveToOwners(plan: Plan, startedElsewhere: List<ComposeProject>) {
        val repository = config.baseRepositoryPath
        val owners = startedElsewhere.mapNotNull { project -> plan.ownerLeft(project)?.let { project.name to it } }.toMap()
        recorded(Unit) { registry ->
            owners.forEach { (project, owner) -> registry.record(repository, ComposeRegistryEntry(project, normalizePath(owner))) }
            registry.forget(repository, plan.ofRemoved.filter { it.project in owners }.toSet())
        }
    }

    private suspend fun <T : Any> recorded(fallback: T, read: (ComposeProjectRegistry) -> T): T = recordedOrNull(read) ?: fallback

    private suspend fun <T : Any> recordedOrNull(read: (ComposeProjectRegistry) -> T): T? =
        composeRegistry?.let { runSuspendCatching { read(it) }.getOrNull() }

    private data class Plan(
        val takeDown: Set<String>,
        val kept: List<KeptComposeProject>,
        val ofRemoved: List<ComposeRegistryEntry>,
        val removed: Set<String>,
        val remaining: Map<String, String>?,
    ) {
        fun startedOutsideRemoved(project: ComposeProject): Boolean {
            val owners = ownersOf(project)
            if (owners.any { it in removed }) return false
            return if (remaining == null) owners.isNotEmpty() else owners.any { it in remaining }
        }

        fun ownerLeft(project: ComposeProject): String? = ownersOf(project).firstNotNullOfOrNull { remaining?.get(it) }

        private fun ownersOf(project: ComposeProject): List<String> = project.configFiles.mapNotNull { file ->
            val key = canonicalFileKey(file)
            val owner = (removed + remaining.orEmpty().keys).filter { isInsideDirectory(key, it) }.maxByOrNull { it.length }.orEmpty()
            owner.takeIf { it in removed || pathExists(file) }
        }
    }
}
