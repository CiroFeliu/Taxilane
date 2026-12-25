package dev.taxilane.diagnostics

import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.Redactor

fun diagnosticsRedactor(home: String, projects: () -> List<Project>, branches: () -> Collection<String>): Redactor {
    val savedProjects = { runCatching(projects).getOrDefault(emptyList()) }
    return Redactor(
        home = home,
        userName = System.getProperty("user.name").orEmpty(),
        projectNames = { savedProjects().map { it.name } },
        branchNames = { runCatching(branches).getOrDefault(emptyList()) },
        folders = { savedProjects().flatMap { listOf(it.config.baseRepositoryPath, it.config.worktreesRoot) } },
    )
}
