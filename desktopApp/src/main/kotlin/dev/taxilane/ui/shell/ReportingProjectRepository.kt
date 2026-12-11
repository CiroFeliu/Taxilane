package dev.taxilane.ui.shell

import dev.taxilane.domain.io.ProjectRepository
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectsFileReplaced
import java.util.concurrent.atomic.AtomicReference

class ReportingProjectRepository(private val projects: ProjectRepository) : ProjectRepository by projects {

    private val pending = AtomicReference<ProjectsFileReplaced?>(null)

    val replaced: ProjectsFileReplaced? get() = pending.get()

    override fun save(project: Project) = reporting { projects.save(project) }

    override fun delete(id: String) = reporting { projects.delete(id) }

    fun acknowledge(shown: List<Throwable>) {
        pending.getAndUpdate { current -> current.takeUnless { replaced -> shown.any { it === replaced } } }
    }

    private fun reporting(write: () -> Unit) {
        try {
            write()
        } catch (problem: ProjectsFileReplaced) {
            pending.set(problem)
        }
    }
}
