package dev.taxilane.diagnostics

import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import kotlin.test.Test
import kotlin.test.assertEquals

class DiagnosticsRedactorTest {

    @Test
    fun `a saved project's folders, name and branches are hidden`() {
        val config = ProjectConfig("/Volumes/This is Acme", "/Volumes/Work is here", emptyList())
        val redactor = diagnosticsRedactor("/Users/jane", { listOf(Project("1", "main-repo", config)) }, { listOf("feature/TASK-123") })

        assertEquals("<path> isn't a repository", redactor.redact("/Volumes/This is Acme isn't a repository"))
        assertEquals("<path> isn't a folder", redactor.redact("/Volumes/Work is here isn't a folder"))
        assertEquals("<project> on <branch>", redactor.redact("main-repo on feature/TASK-123"))
    }

    @Test
    fun `projects and branches that can't be read don't stop the redaction`() {
        val redactor = diagnosticsRedactor("/Users/jane", { error("unreadable") }, { error("unreadable") })

        assertEquals("<path> is locked", redactor.redact("/Users/jane/Acme Work is locked"))
    }
}
