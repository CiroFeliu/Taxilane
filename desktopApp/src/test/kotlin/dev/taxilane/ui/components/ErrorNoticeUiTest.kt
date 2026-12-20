package dev.taxilane.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.taxilane.domain.model.ResourceKind
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.i18n.LocalStrings
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ErrorNoticeUiTest {

    private val calls = mutableListOf<String>()
    private val actions = ErrorFixActions(openProjectSettings = { calls += "project:$it" }, openPreferences = { calls += "preferences" })
    private val missingRepository = WorktreeError.BaseRepositoryNotFound("~/projects/main-repo")

    private fun ComposeUiTest.show(error: Throwable, fixes: ErrorFixActions? = actions, projectId: String? = null, onRetry: (() -> Unit)? = null) {
        setContent {
            CompositionLocalProvider(LocalStrings provides EnglishStrings, LocalErrorFixActions provides fixes) {
                MaterialTheme { ErrorNotice(error = error, onDismiss = null, projectId = projectId, onRetry = onRetry) }
            }
        }
    }

    @Test
    fun `an error of a project's settings opens them and can be retried`() = runComposeUiTest {
        show(missingRepository, projectId = "main-repo", onRetry = { calls += "retry" })

        onNodeWithText(EnglishStrings.openProjectSettings).performClick()
        onNodeWithText(EnglishStrings.tryAgain).performClick()

        assertEquals(listOf("project:main-repo", "retry"), calls)
    }

    @Test
    fun `an error of a project's settings without a project offers no fix`() = runComposeUiTest {
        show(missingRepository)

        onNodeWithText(EnglishStrings.openProjectSettings).assertDoesNotExist()
        onNodeWithText(EnglishStrings.tryAgain).assertDoesNotExist()
    }

    @Test
    fun `a full pool opens the preferences`() = runComposeUiTest {
        show(WorktreeError.ResourcePoolFull(ResourceKind.EMULATOR, limit = 1, holders = emptyList()))

        onNodeWithText(EnglishStrings.openPreferences).performClick()

        assertEquals(listOf("preferences"), calls)
    }

    @Test
    fun `an error without a known fix can still be retried`() = runComposeUiTest {
        show(WorktreeError.GitCommandFailed(listOf("git", "status"), 1, "fatal"), onRetry = { calls += "retry" })

        onNodeWithText(EnglishStrings.technicalDetails).assertIsDisplayed()
        onNodeWithText(EnglishStrings.tryAgain).performClick()

        assertEquals(listOf("retry"), calls)
    }

    @Test
    fun `an error whose tool said nothing shows no technical details`() = runComposeUiTest {
        show(WorktreeError.EmulatorExitedEarly("emulator-5554", " "), fixes = null)

        onNodeWithText(EnglishStrings.technicalDetails).assertDoesNotExist()
    }
}
