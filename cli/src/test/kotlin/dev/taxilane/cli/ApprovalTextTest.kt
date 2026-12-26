package dev.taxilane.cli

import dev.taxilane.domain.model.CustomPool
import dev.taxilane.domain.model.CustomPoolVariable
import dev.taxilane.domain.model.RepositoryApprovalSubject
import dev.taxilane.domain.model.hasInvisibleCharacters
import dev.taxilane.domain.model.parsePoolTemplate
import kotlin.test.Test
import kotlin.test.assertEquals

class ApprovalTextTest {

    private val hidden = "a\u202Eb"
    private val shown = "a\\u202eb"

    @Test
    fun `every text of an approval escapes its invisible characters`() {
        val template = parsePoolTemplate(hidden)
        val subject = RepositoryApprovalSubject(
            commands = listOf(listOf("run", hidden)),
            variables = listOf(hidden to hidden),
            envFile = hidden,
            pools = listOf(CustomPool(hidden, 1, listOf(template), listOf(template), listOf(CustomPoolVariable(hidden, template)))),
            nodeInstall = true,
            pythonInstall = true,
        )

        val lines = approvalSubjectLines(hidden, subject).lines()

        assertEquals(emptyList(), lines.filter(::hasInvisibleCharacters))
        assertEquals(
            listOf(
                "Post-creation commands declared by $shown:",
                "  run '$shown'",
                "Environment variables declared by $shown:",
                "  $shown = $shown",
                "Environment file: $shown",
                "Pools declared by $shown:",
                "  $shown (at most 1 at once)",
                "    acquire: '$shown'",
                "    release: '$shown'",
                "    $shown = $shown",
                NODE_INSTALL_APPROVAL_LINE,
                PYTHON_INSTALL_APPROVAL_LINE,
                "",
            ),
            lines,
        )
    }

    @Test
    fun `an approval without anything declared has no lines`() {
        assertEquals("", approvalSubjectLines("~/projects/main-repo", RepositoryApprovalSubject()))
    }
}
