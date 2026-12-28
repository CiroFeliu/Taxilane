package dev.taxilane.ui.shell

import dev.taxilane.domain.model.AgentFileFailure
import dev.taxilane.domain.model.AgentFileProblem
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.taxilane.domain.usecase.UninstallItem
import dev.taxilane.domain.usecase.UninstallItemKind
import dev.taxilane.domain.usecase.UninstallOutcome
import dev.taxilane.domain.usecase.UninstallPreview
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.i18n.LocalStrings
import dev.taxilane.ui.i18n.SpanishStrings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class UninstallUiTest {

    private val hooks = UninstallItem(UninstallItemKind.CLAUDE_HOOKS, "/home/dev/.claude/settings.json")
    private val folder = UninstallItem(UninstallItemKind.TAXILANE_FOLDER, "/home/dev/.taxilane")
    private var applied = 0
    private var exited = false

    private fun state(preview: UninstallPreview = UninstallPreview(listOf(hooks, folder)), failing: Boolean = false) = UninstallState(
        UninstallActions(
            preview = { preview },
            apply = { items ->
                applied++
                items.map { UninstallOutcome(it, if (failing && it == hooks) "Claude Code's settings file isn't valid" else null) }
            },
            releaseLock = {},
            acquireLock = {},
            exit = { exited = true },
        ),
    )

    @Test
    fun `the dialog lists the items and cancelling removes nothing`() = runComposeUiTest {
        val state = state()
        setContent {
            CompositionLocalProvider(LocalStrings provides EnglishStrings) {
                MaterialTheme { Column { UninstallSection(state) } }
            }
        }

        onNodeWithTag(UninstallButtonTag).performClick()
        waitForIdle()

        onNodeWithText("Claude Code hooks: /home/dev/.claude/settings.json").assertIsDisplayed()
        onNodeWithText("Taxilane folder: /home/dev/.taxilane").assertIsDisplayed()
        onNodeWithText("Cancel").performClick()
        waitForIdle()

        assertEquals(0, applied)
        assertEquals(false, exited)
        onNodeWithText("Uninstall and quit").assertDoesNotExist()
    }

    @Test
    fun `confirming removes the items and quits`() = runComposeUiTest {
        val state = state()
        setContent {
            CompositionLocalProvider(LocalStrings provides EnglishStrings) {
                MaterialTheme { Column { UninstallSection(state) } }
            }
        }

        onNodeWithTag(UninstallButtonTag).performClick()
        waitForIdle()
        onNodeWithText("Uninstall and quit").performClick()
        waitForIdle()

        assertEquals(1, applied)
        assertTrue(exited)
    }

    @Test
    fun `a failure stays open and names the settings file`() = runComposeUiTest {
        val state = state(failing = true)
        setContent {
            CompositionLocalProvider(LocalStrings provides EnglishStrings) {
                MaterialTheme { Column { UninstallSection(state) } }
            }
        }

        onNodeWithTag(UninstallButtonTag).performClick()
        waitForIdle()
        onNodeWithText("Uninstall and quit").performClick()
        waitForIdle()

        assertEquals(false, exited)
        onNodeWithText("Some items couldn't be removed").assertIsDisplayed()
        onNodeWithText("Claude Code hooks (/home/dev/.claude/settings.json): Claude Code's settings file isn't valid").assertIsDisplayed()
    }

    @Test
    fun `a clean machine says only the app quits, and the Herdr note shows, in Spanish`() = runComposeUiTest {
        val state = state(UninstallPreview(emptyList(), listOf("herdr", "plugin", "uninstall", "taxilane.worktrees")))
        setContent {
            CompositionLocalProvider(LocalStrings provides SpanishStrings) {
                MaterialTheme { Column { UninstallSection(state) } }
            }
        }

        onNodeWithText("Desinstalar Taxilane…").performClick()
        waitForIdle()

        onNodeWithText("Taxilane no dejó nada más en esta máquina; desinstalar solo cierra la app.").assertIsDisplayed()
        onNodeWithText("El plugin de Taxilane para Herdr se queda; quítalo con: herdr plugin uninstall taxilane.worktrees").assertIsDisplayed()
    }

    @Test
    fun `an item that can't be removed says why before confirming`() = runComposeUiTest {
        val problem = AgentFileFailure(AgentFileProblem.NotWritable("/home/dev/dotfiles/settings.json"))
        val state = state(UninstallPreview(listOf(hooks.copy(problem = problem))))
        setContent {
            CompositionLocalProvider(LocalStrings provides EnglishStrings) {
                MaterialTheme { Column { UninstallSection(state) } }
            }
        }

        onNodeWithTag(UninstallButtonTag).performClick()
        waitForIdle()

        onNodeWithText("/home/dev/dotfiles/settings.json can't be written, so it was left unchanged.").assertIsDisplayed()
        assertEquals(0, applied)
    }
}
