package dev.taxilane.ui

val isMacOs: Boolean = System.getProperty("os.name")?.contains("mac", ignoreCase = true) == true

fun isShortcutModifier(meta: Boolean, ctrl: Boolean, mac: Boolean = isMacOs): Boolean = if (mac) meta else ctrl
