package dev.taxilane.cli

internal fun noOrcaTerminalsLine(device: String): String =
    "taxilane: $device may not be in Orca's emulator view: Orca lists no terminal in the worktree; open one there and run this command again"
