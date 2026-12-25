package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.MultirepoSource
import dev.taxilane.domain.io.ProjectRepository
import dev.taxilane.domain.model.CheckState
import dev.taxilane.domain.model.InstallationCheck
import dev.taxilane.domain.model.InstallationFinding
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.MultirepoDeclaration
import dev.taxilane.domain.model.MultirepoProblem
import dev.taxilane.domain.model.MultirepoRepository
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.normalizePath
import dev.taxilane.domain.model.runSuspendCatching

class CheckMultireposUseCase(
    private val source: MultirepoSource,
    private val resolve: ResolveMultirepoUseCase,
    private val detectGroups: DetectGroupsUseCase,
    private val projects: ProjectRepository,
) {

    suspend operator fun invoke(): List<InstallationCheck> = source.knownFolders().map { check(normalizePath(it)) }

    private suspend fun check(folder: String): InstallationCheck {
        val unread = Multirepo(folder, MultirepoDeclaration())
        val declaration = runSuspendCatching { source.read(folder) }.getOrElse { error ->
            return result(unread, emptyList(), 0, listOf(problemOf(unread, error)))
        } ?: return result(unread, emptyList(), 0, listOf(MultirepoProblem.DeclarationMissing))
        val multirepo = resolve.build(folder, declaration)
        val problems = mutableListOf<MultirepoProblem>()
        runSuspendCatching { resolve.validateDeclaration(multirepo) }.onFailure { error -> problems += problemOf(multirepo, error) }
        val unusable = multirepo.repositories.mapNotNull { repository -> problemOf(repository)?.let { repository.alias to it } }.toMap()
        problems += unusable.values
        if (!multirepo.approved) problems += MultirepoProblem.NotTrusted
        val registered = runSuspendCatching { projects.list() }.getOrDefault(emptyList())
        val members = multirepoMembers(multirepo, registered).filter { it.alias !in unusable }
        val worktrees = detectGroups(members)
        problems += worktrees.failures.map { (alias, error) -> MultirepoProblem.ListingFailed(alias, error.message) }
        problems += worktrees.groups.flatMap { group ->
            group.worktrees.filter { it.worktree.isPrunable }.map { MultirepoProblem.GroupWorktreeMissing(group.branch, it.alias, it.worktree.path) }
        }
        return result(multirepo, multirepo.repositories.map { it.alias }, worktrees.groups.size, problems)
    }

    private fun problemOf(multirepo: Multirepo, error: Throwable): MultirepoProblem = when (error) {
        is WorktreeError.InvalidMultirepo -> MultirepoProblem.InvalidDeclaration(error.path, error.detail)
        is WorktreeError.LocalFileUnreadable -> MultirepoProblem.ReadFailed(error.path, error.reason)
        else -> MultirepoProblem.ReadFailed(multirepo.declarationPath, error.message)
    }

    private suspend fun problemOf(repository: MultirepoRepository): MultirepoProblem? =
        runSuspendCatching { resolve.isMissing(repository) }.fold(
            onSuccess = { missing -> if (missing) MultirepoProblem.RepositoryMissing(repository.alias, repository.path) else null },
            onFailure = { error -> MultirepoProblem.ListingFailed(repository.alias, error.message) },
        )

    private fun result(multirepo: Multirepo, repositories: List<String>, groups: Int, problems: List<MultirepoProblem>): InstallationCheck {
        val state = when {
            problems.any { it.blocking } -> CheckState.FAILED
            problems.isNotEmpty() -> CheckState.WARNING
            else -> CheckState.PASSED
        }
        return InstallationCheck(state, InstallationFinding.MultirepoCheck(multirepo.folder, multirepo.name, repositories, groups, problems))
    }
}
