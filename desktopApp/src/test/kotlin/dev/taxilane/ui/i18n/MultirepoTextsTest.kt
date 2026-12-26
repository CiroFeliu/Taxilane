package dev.taxilane.ui.i18n

import dev.taxilane.domain.model.CheckState
import dev.taxilane.domain.model.InstallationCheck
import dev.taxilane.domain.model.InstallationFinding
import dev.taxilane.domain.model.LegacyLeftover
import dev.taxilane.domain.model.MultirepoProblem
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.hasInvisibleCharacters
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MultirepoTextsTest {

    private val languages = listOf(EnglishStrings, SpanishStrings)
    private val folder = "/projects/pro\u202Educt"

    private fun assertEscaped(texts: List<String>) = texts.forEach { text ->
        assertTrue("pro\\u202educt" in text, text)
        assertEquals(emptyList(), text.lines().filter(::hasInvisibleCharacters))
    }

    @Test
    fun `the texts about a multirepo escape its name and paths in every language`() = languages.forEach { strings ->
        assertEscaped(
            listOf(
                strings.multirepoFolderUnreachable(folder),
                strings.multirepoDeclarationMissing(folder),
                strings.multirepoDeclarationInvalid(folder),
                strings.multirepoReadFailed(folder),
                strings.removeMultirepoMessage(folder),
                strings.deleteMultirepoTitle(folder),
                strings.outsideMultirepoParent(folder),
                strings.multirepoInsideRepository(folder),
                strings.useWorktreesFolder(folder),
                strings.notARepository(folder),
                strings.folderIsMultirepoWorkspace(folder, folder),
                strings.leftover(LegacyLeftover.MultirepoDeclaration(folder)),
            ),
        )
    }

    @Test
    fun `the errors about a multirepo escape its path in every language`() = languages.forEach { strings ->
        val errors = listOf(
            WorktreeError.InvalidMultirepo(folder, "the path $folder is taken"),
            WorktreeError.MultirepoNotFound(folder),
            WorktreeError.MultirepoNeedsReview(folder),
            WorktreeError.LocalFileUnreadable("$folder/.taxilane-multirepo.json", "denied"),
            WorktreeError.OrcaMultirepoFolderNotOpen(folder),
            WorktreeError.HerdrAgentNotStarted("p1", "claude", folder),
        )

        assertEscaped(errors.map { error -> strings.describe(error).let { "${it.summary} ${it.nextStep} ${it.details?.asPlainText().orEmpty()}" } })
    }

    @Test
    fun `the installation check escapes the multirepo's name and folder in every language`() = languages.forEach { strings ->
        val finding = InstallationFinding.MultirepoCheck(folder, "pro\u202Educt", listOf("app"), 1, emptyList())
        val broken = finding.copy(problems = listOf(MultirepoProblem.NotTrusted, MultirepoProblem.InvalidDeclaration(folder, "bad\u200B")))

        assertEscaped(
            listOf(
                strings.installationSummary(InstallationCheck(CheckState.PASSED, finding)),
                strings.installationSummary(InstallationCheck(CheckState.WARNING, broken)),
                strings.installationFix(InstallationCheck(CheckState.WARNING, broken))!!,
            ),
        )
    }

    @Test
    fun `the fix of a multirepo whose folder is shown escaped says where its exact folder is`() = languages.forEach { strings ->
        val finding = InstallationFinding.MultirepoCheck(folder, "product", listOf("app"), 1, listOf(MultirepoProblem.NotTrusted))
        val fix = strings.installationFix(InstallationCheck(CheckState.WARNING, finding))!!

        assertTrue("taxilane multirepo trust <" in fix && "taxilane multirepo list --json" in fix, fix)
    }
}
