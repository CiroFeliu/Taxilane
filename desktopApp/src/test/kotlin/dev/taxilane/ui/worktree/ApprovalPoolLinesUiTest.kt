package dev.taxilane.ui.worktree

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.taxilane.domain.model.CustomPool
import dev.taxilane.domain.model.CustomPoolVariable
import dev.taxilane.domain.model.RepositoryApprovalSubject
import dev.taxilane.domain.model.parsePoolTemplate
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.i18n.SpanishStrings
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ApprovalPoolLinesUiTest {

    private val db = CustomPool(
        "db",
        3,
        listOf(parsePoolTemplate("./scripts/db-up.sh"), parsePoolTemplate("\${slot}")),
        listOf(parsePoolTemplate("./scripts/db-down.sh"), parsePoolTemplate("\${slot}")),
        listOf(CustomPoolVariable("DATABASE_URL", parsePoolTemplate("postgres://localhost/app_\${slot}"))),
    )
    private val gpu = CustomPool("gpu", 1, listOf(parsePoolTemplate("claim")))

    @Test
    fun `the approval shows each pool with its commands and variables`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                Column { ApprovalSubjectLines(RepositoryApprovalSubject(pools = listOf(db, gpu)), EnglishStrings) }
            }
        }

        onNodeWithText("Pools").assertExists()
        onNodeWithText("db, at most 3 at once").assertExists()
        onNodeWithText("acquire: ./scripts/db-up.sh '\${slot}'").assertExists()
        onNodeWithText("release: ./scripts/db-down.sh '\${slot}'").assertExists()
        onNodeWithText("DATABASE_URL = postgres://localhost/app_\${slot}").assertExists()
        onNodeWithText("gpu, at most 1 at once").assertExists()
        onNodeWithText("acquire: claim").assertExists()
    }

    @Test
    fun `the approval shows invisible characters escaped`() = runComposeUiTest {
        val hidden = "a\u202Eb\nc"
        val shown = "a\\u202eb\\u000ac"
        val template = parsePoolTemplate(hidden)
        val subject = RepositoryApprovalSubject(
            commands = listOf(listOf("run", hidden)),
            variables = listOf("NAME" to hidden),
            envFile = hidden,
            pools = listOf(CustomPool("db", 1, listOf(parsePoolTemplate("up"), template), listOf(parsePoolTemplate("down"), template), listOf(CustomPoolVariable("URL", template)))),
        )
        setContent {
            MaterialTheme {
                Column { ApprovalSubjectLines(subject, EnglishStrings) }
            }
        }

        onNodeWithText("run '$shown'").assertExists()
        onNodeWithText("NAME = $shown").assertExists()
        onNodeWithText(EnglishStrings.approvalEnvFile(shown)).assertExists()
        onNodeWithText("acquire: up '$shown'").assertExists()
        onNodeWithText("release: down '$shown'").assertExists()
        onNodeWithText("URL = $shown").assertExists()
    }

    @Test
    fun `the pool texts read in Spanish`() {
        assertEquals("db, como máximo 3 a la vez", SpanishStrings.approvalPool("db", 3))
        assertEquals("Pools", SpanishStrings.approvalPoolsTitle)
    }
}
