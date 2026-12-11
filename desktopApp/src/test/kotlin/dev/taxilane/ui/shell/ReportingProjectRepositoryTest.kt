package dev.taxilane.ui.shell

import dev.taxilane.domain.FakeProjectRepository
import dev.taxilane.domain.io.ProjectRepository
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.ProjectsFileReplaced
import dev.taxilane.domain.model.WorktreeError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class ReportingProjectRepositoryTest {

    private val api = Project(id = "api", name = "api", config = ProjectConfig(baseRepositoryPath = "~/projects/api", worktreesRoot = "~/projects", secretFiles = emptyList()))
    private val replaced = ProjectsFileReplaced("~/.taxilane/projects.json", "unexpected token")
    private val stored = FakeProjectRepository()

    private fun replacing(): ProjectRepository = object : ProjectRepository by stored {
        override fun save(project: Project) {
            stored.save(project)
            throw replaced
        }

        override fun delete(id: String) {
            stored.delete(id)
            throw replaced
        }
    }

    @Test
    fun `a save that replaced the projects file succeeds and keeps the problem until it is shown and acknowledged`() {
        val repository = ReportingProjectRepository(replacing())

        repository.save(api)

        assertEquals(listOf(api), repository.list())
        assertEquals(replaced, repository.replaced)

        repository.acknowledge(emptyList())

        assertEquals(replaced, repository.replaced)

        repository.acknowledge(listOf(replaced))

        assertNull(repository.replaced)
    }

    @Test
    fun `a removal that replaced the projects file succeeds and keeps the problem`() {
        stored.save(api)
        val repository = ReportingProjectRepository(replacing())

        repository.delete("api")

        assertEquals(emptyList(), repository.list())
        assertEquals(replaced, repository.replaced)
    }

    @Test
    fun `other failures still reach the caller`() {
        val failure = WorktreeError.LocalFileFromNewerVersion("~/.taxilane/projects.json", 2, 1)
        val repository = ReportingProjectRepository(object : ProjectRepository by stored {
            override fun save(project: Project) = throw failure
        })

        assertEquals(failure, assertFailsWith<WorktreeError.LocalFileFromNewerVersion> { repository.save(api) })
        assertNull(repository.replaced)
    }
}
