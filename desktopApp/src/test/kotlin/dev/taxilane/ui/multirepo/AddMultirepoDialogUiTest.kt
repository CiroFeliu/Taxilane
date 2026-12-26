package dev.taxilane.ui.multirepo

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.taxilane.ui.i18n.EnglishStrings
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class AddMultirepoDialogUiTest {

    private val product = "/home/dev/projects/product"
    private val app = "$product/product-app"

    @Test
    fun `the dialog can't be cancelled while the multirepo is saved`() = runComposeUiTest {
        val saving = TestScope()
        val state = AddMultirepoState(FakeMultirepoSetup(repositories = setOf(app), folders = mapOf(product to listOf(app))), saving)
        state.choose(product)
        saving.advanceUntilIdle()
        state.confirm {}
        var dismissed = 0
        setContent { MaterialTheme { AddMultirepoDialog(state, onDismiss = { dismissed++ }, onAdded = {}, pickFolder = { _, _ -> null }) } }

        assertTrue(state.isSaving)
        onNodeWithText(EnglishStrings.cancel).assertIsNotEnabled()
        onNodeWithText(EnglishStrings.chooseFolder).assertIsNotEnabled()
        assertTrue(dismissed == 0)
    }

    @Test
    fun `the dialog escapes the invisible characters of the chosen folder and its repositories`() = runComposeUiTest {
        val folder = "/home/dev/projects/pro\u202Educt"
        val repository = "$folder/ap\u200Bi"
        val inspecting = TestScope()
        val state = AddMultirepoState(FakeMultirepoSetup(repositories = setOf(repository), folders = mapOf(folder to listOf(repository))), inspecting)
        state.choose(folder)
        inspecting.advanceUntilIdle()
        setContent { MaterialTheme { AddMultirepoDialog(state, onDismiss = {}, onAdded = {}, pickFolder = { _, _ -> null }) } }

        onNodeWithText("/home/dev/projects/pro\\u202educt").assertExists()
        onNodeWithText("ap\\u200bi").assertExists()
        onNodeWithText("/home/dev/projects/pro\\u202educt-worktrees/", substring = true).assertExists()
    }
}
