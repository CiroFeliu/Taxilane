package dev.taxilane.ui

val isMacOs: Boolean = System.getProperty("os.name").contains("mac", ignoreCase = true)

fun isShortcutModifier(meta: Boolean, ctrl: Boolean, mac: Boolean = isMacOs): Boolean = if (mac) meta else ctrl
