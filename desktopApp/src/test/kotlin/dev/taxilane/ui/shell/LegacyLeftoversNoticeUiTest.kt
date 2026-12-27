package dev.taxilane.ui.shell

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.taxilane.domain.model.LegacyLeftover
import dev.taxilane.domain.model.LegacyMigrationFailure
import dev.taxilane.domain.model.LegacyMigrationReport
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.i18n.LocalStrings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class LegacyLeftoversNoticeUiTest {

    private val strings = EnglishStrings
    private val app = LegacyLeftover.MacApp("/Applications/ShogunAi.app")
    private val failure = LegacyMigrationFailure(LegacyLeftover.HerdrPlugin, "install failed")
    private var leftovers = listOf<LegacyLeftover>(app)
    private var startupFailures = emptyList<LegacyMigrationFailure>()
    private val report = CompletableDeferred<LegacyMigrationReport>()

    private fun ComposeUiTest.show(): LegacyLeftoversState {
        val state = LegacyLeftoversState(LegacyLeftoversActions({ startupFailures }, { leftovers }, { report.await() }), UnconfinedTestDispatcher())
        setContent {
            CompositionLocalProvider(LocalStrings provides strings) { MaterialTheme { LegacyLeftoversNotice(state) } }
        }
        waitForIdle()
        return state
    }

    private fun reportOf(failed: List<LegacyMigrationFailure>, remaining: List<LegacyLeftover>) =
        LegacyMigrationReport(listOf(app), failed, remaining, emptyList(), emptyList(), emptyList())

    @Test
    fun `migrating lists what is left, asks first and shows what couldn't be done`() = runComposeUiTest {
        val state = show()
        onNodeWithText(strings.leftoversNotice).assertIsDisplayed()
        onNodeWithText(strings.leftover(app)).assertIsDisplayed()

        onNodeWithText(strings.leftoversMigrate).performClick()
        onNodeWithText(strings.leftoversConfirmIntro).assertIsDisplayed()
        onNodeWithText(strings.leftoversCancel).performClick()
        assertEquals(false, state.confirming)

        onNodeWithText(strings.leftoversMigrate).performClick()
        onAllNodesWithText(strings.leftoversMigrate).onLast().performClick()
        onNodeWithText(strings.leftoversMigrating).assertIsNotEnabled()
        report.complete(reportOf(listOf(failure), listOf(failure.leftover)))
        waitForIdle()

        onAllNodesWithText(strings.leftoverFailed(failure.leftover, failure.reason)).onFirst().assertIsDisplayed()
    }

    @Test
    fun `a startup failure with nothing left has nothing to migrate`() = runComposeUiTest {
        leftovers = emptyList()
        startupFailures = listOf(failure)

        show()

        onNodeWithText(strings.leftoverFailed(failure.leftover, failure.reason)).assertIsDisplayed()
        onNodeWithText(strings.leftoversMigrate).assertIsNotEnabled()
    }

    @Test
    fun `a complete migration says so until it is dismissed`() = runComposeUiTest {
        val state = show()
        state.requestMigration()
        waitForIdle()
        onAllNodesWithText(strings.leftoversMigrate).onLast().performClick()
        report.complete(reportOf(emptyList(), emptyList()))
        waitForIdle()

        onNodeWithText(strings.leftoversComplete).assertIsDisplayed()
    }
}
