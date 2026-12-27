package dev.taxilane.ui.shell

import java.awt.Image
import java.awt.Taskbar
import java.awt.Toolkit

fun systemDock(supported: Boolean = Taskbar.isTaskbarSupported()): ((Image) -> Unit)? {
    if (!supported) return null
    val taskbar = Taskbar.getTaskbar()
    return if (taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) taskbar::setIconImage else null
}

fun setDockIcon(dock: ((Image) -> Unit)? = systemDock()) {
    if (dock == null) return
    dock(Toolkit.getDefaultToolkit().createImage(Thread.currentThread().contextClassLoader.getResource("icons/dock.png")))
}
