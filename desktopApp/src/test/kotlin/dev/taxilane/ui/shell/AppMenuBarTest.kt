package dev.taxilane.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.window.FrameWindowScope
import org.junit.Assume.assumeFalse
import java.awt.GraphicsEnvironment
import java.awt.event.InputEvent
import java.awt.event.KeyEvent
import javax.swing.JMenu
import javax.swing.JMenuBar
import javax.swing.KeyStroke
import javax.swing.SwingUtilities
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.fail

class AppMenuBarTest {

    private val calls = mutableListOf<String>()
    private val windows = mutableListOf<ComposeWindow>()

    @BeforeTest
    fun requireDisplay() {
        assumeFalse(GraphicsEnvironment.isHeadless())
    }

    @AfterTest
    fun closeWindows() {
        SwingUtilities.invokeAndWait { windows.forEach(ComposeWindow::dispose) }
    }

    private fun render(content: @Composable FrameWindowScope.() -> Unit): JMenuBar {
        lateinit var window: ComposeWindow
        SwingUtilities.invokeAndWait {
            window = ComposeWindow()
            windows += window
            window.setContent(content = content)
            window.addNotify()
        }
        val deadline = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < deadline) {
            var bar: JMenuBar? = null
            SwingUtilities.invokeAndWait { bar = window.jMenuBar?.takeIf { it.menuCount > 0 } }
            bar?.let { return it }
            Thread.sleep(20)
        }
        fail("The menu bar was never composed")
    }

    private fun JMenuBar.menus(): List<JMenu> = (0 until menuCount).map(::getMenu)

    private fun JMenu.labels(): List<String> = (0 until itemCount).map { getItem(it)?.text ?: "—" }

    @Test
    fun `the menu bar shows every menu, separator, shortcut and state, and its items reach the app`() {
        val menus = listOf(
            AppMenu(
                "File",
                listOf(
                    AppMenuEntry.Item("New", { calls += "new" }, KeyShortcut(Key.N, ctrl = true)),
                    AppMenuEntry.Separator,
                    AppMenuEntry.Item("Quit", { calls += "quit" }, enabled = false),
                ),
            ),
            AppMenu("Help", listOf(AppMenuEntry.Item("About", { calls += "about" }))),
        )

        val bar = render { AppMenuBar(menus) }

        assertEquals(listOf("File", "Help"), bar.menus().map { it.text })
        assertEquals(listOf("New", "—", "Quit"), bar.menus()[0].labels())
        assertEquals(listOf("About"), bar.menus()[1].labels())
        val new = bar.menus()[0].getItem(0)
        assertEquals(KeyStroke.getKeyStroke(KeyEvent.VK_N, InputEvent.CTRL_DOWN_MASK), new.accelerator)
        assertNull(bar.menus()[1].getItem(0).accelerator)
        assertFalse(bar.menus()[0].getItem(2).isEnabled)
        SwingUtilities.invokeAndWait {
            new.doClick()
            bar.menus()[1].getItem(0).doClick()
        }
        assertEquals(listOf("new", "about"), calls)
    }
}
