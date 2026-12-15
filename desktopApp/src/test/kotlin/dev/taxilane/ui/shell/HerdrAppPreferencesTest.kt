package dev.taxilane.ui.shell

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.taxilane.domain.FakeToolDetector
import dev.taxilane.domain.FakeToolPreferenceRepository
import dev.taxilane.domain.io.HerdrAppPreferenceRepository
import dev.taxilane.domain.model.DetectedTools
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.i18n.LocalStrings
import dev.taxilane.ui.i18n.SpanishStrings
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class HerdrAppPreferencesTest {

    private val repository = MemoryHerdrAppPreferences()

    private fun tools(runners: Set<RunnerId>) =
        ToolsPreferences(FakeToolPreferenceRepository(), FakeToolDetector(DetectedTools(runners = runners)), herdrApp = HerdrAppPreferences(repository))
            .also { runBlocking { it.refresh() } }

    private fun ComposeUiTest.show(tools: ToolsPreferences) = setContent {
        CompositionLocalProvider(LocalStrings provides EnglishStrings) {
            MaterialTheme { Column { ToolsSection(tools) } }
        }
    }

    @Test
    fun `the setting starts off and checking it saves it`() = runComposeUiTest {
        show(tools(setOf(RunnerId.HERDR_APP)))

        onNodeWithTag(HERDR_APP_DELETES_BRANCHES_TAG).assertIsOff()
        onNodeWithTag(HERDR_APP_DELETES_BRANCHES_TAG).performClick()
        onNodeWithTag(HERDR_APP_DELETES_BRANCHES_TAG).assertIsOn()
        assertTrue(repository.deletes)
    }

    @Test
    fun `the setting is hidden without the Herdr app`() = runComposeUiTest {
        show(tools(setOf(RunnerId.HERDR)))

        onNodeWithTag(HERDR_APP_DELETES_BRANCHES_TAG).assertDoesNotExist()
        onNodeWithText(EnglishStrings.herdrAppDeletesMergedBranchesHint).assertDoesNotExist()
    }

    @Test
    fun `the setting is hidden until the tools are detected`() {
        val tools = ToolsPreferences(FakeToolPreferenceRepository(), FakeToolDetector())

        assertFalse(tools.herdrAppInstalled)
        assertFalse(tools.herdrApp.deletesMergedBranches)
    }

    @Test
    fun `the setting reads in Spanish`() = runComposeUiTest {
        repository.deletes = true
        val preferences = HerdrAppPreferences(repository)
        setContent {
            CompositionLocalProvider(LocalStrings provides SpanishStrings) {
                MaterialTheme { Column { HerdrAppBranchesChoice(preferences) } }
            }
        }

        onNodeWithText(SpanishStrings.herdrAppDeletesMergedBranches).assertExists()
        onNodeWithTag(HERDR_APP_DELETES_BRANCHES_TAG).assertIsOn()
    }

    private class MemoryHerdrAppPreferences : HerdrAppPreferenceRepository {
        var deletes = false

        override fun deletesMergedBranches(): Boolean = deletes

        override fun saveDeletesMergedBranches(deletes: Boolean) {
            this.deletes = deletes
        }
    }
}
