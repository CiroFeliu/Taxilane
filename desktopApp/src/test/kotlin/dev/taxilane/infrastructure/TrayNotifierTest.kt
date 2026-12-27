package dev.taxilane.infrastructure

import org.junit.Assume.assumeTrue
import java.awt.image.BufferedImage
import java.awt.event.ActionEvent
import java.awt.TrayIcon
import java.awt.SystemTray
import dev.taxilane.domain.io.SystemNotification
import dev.taxilane.domain.model.AppRequest
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class TrayNotifierTest {
    private val notification = SystemNotification("Claude needs you", "feature/login · api", "Open", AppRequest.openApp(0))

    @Test
    fun `the balloon shows the title and body and reports its click`() = runTest {
        val shown = mutableListOf<Pair<String, String>>()
        var clicked = 0
        val balloon = object : TrayBalloon {
            override fun display(title: String, body: String, onClick: () -> Unit) {
                shown += title to body
                onClick()
            }
        }

        TrayNotifier(balloon).show(notification) { clicked++ }

        assertEquals(listOf("Claude needs you" to "feature/login · api"), shown)
        assertEquals(1, clicked)
    }

    @Test
    fun `a tray that can't show balloons is quiet`() = runTest {
        val balloon = object : TrayBalloon {
            override fun display(title: String, body: String, onClick: () -> Unit) = throw UnsupportedOperationException("no tray")
        }

        TrayNotifier(balloon).show(notification) {}
    }

    @Test
    fun `one tray icon shows every balloon and a click goes to the last one`() {
        assumeTrue(SystemTray.isSupported())
        val added = mutableListOf<TrayIcon>()
        val shown = mutableListOf<String>()
        val clicks = mutableListOf<String>()
        val balloon = AwtTrayBalloon({ BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB) }, added::add) { _, title, body -> shown += "$title: $body" }

        balloon.display("Claude needs you", "api") { clicks += "first" }
        balloon.display("Claude is done", "app") { clicks += "second" }
        added.single().actionListeners.forEach { it.actionPerformed(ActionEvent(added.single(), 0, "click")) }

        assertEquals(listOf("Claude needs you: api", "Claude is done: app"), shown)
        assertEquals(listOf("second"), clicks)
    }
}
