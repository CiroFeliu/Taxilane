package dev.taxilane.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import java.awt.AWTEvent
import java.awt.Toolkit
import java.awt.Window
import java.awt.event.AWTEventListener
import java.awt.event.WindowEvent
import javax.swing.SwingUtilities

@Composable
fun MainWindowRefocusEffect(mainWindow: () -> Window?, focus: () -> Unit) {
    DisposableEffect(Unit) {
        val closedWindowListener = AWTEventListener { event ->
            val closed = event as? WindowEvent ?: return@AWTEventListener
            if (closed.id == WindowEvent.WINDOW_CLOSED && closed.window !== mainWindow()) {
                SwingUtilities.invokeLater(focus)
            }
        }
        Toolkit.getDefaultToolkit().addAWTEventListener(closedWindowListener, AWTEvent.WINDOW_EVENT_MASK)
        onDispose { Toolkit.getDefaultToolkit().removeAWTEventListener(closedWindowListener) }
    }
}
