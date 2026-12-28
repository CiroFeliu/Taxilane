package dev.taxilane.cli

import dev.taxilane.domain.model.ORCA_KEEPS_SIMULATOR_VERSION

internal const val ORCA_SHUTS_SIMULATOR_DOWN =
    "an Orca older than $ORCA_KEEPS_SIMULATOR_VERSION would shut the simulator down to show another device; " +
        "Orca $ORCA_KEEPS_SIMULATOR_VERSION or newer shows one of them"

internal fun skippedStartLine(kind: String): String {
    val other = if (kind == "emulator") "simulator is running too" else "emulator is running too or it holds a physical device"
    return "taxilane: didn't show the $kind in Orca: the worktree's $other, and $ORCA_SHUTS_SIMULATOR_DOWN"
}

internal fun skippedDeviceLine(name: String): String =
    "taxilane: didn't show $name in Orca: the worktree's simulator is booted, and $ORCA_SHUTS_SIMULATOR_DOWN"
