package dev.taxilane.cli

import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.RunnerOpening
import dev.taxilane.domain.model.RunnerOutcome
import dev.taxilane.domain.model.printable

internal fun openingLine(target: String, opening: RunnerOpening): String {
    val path = printable(target)
    val agent = opening.agent
    val handle = opening.handle
    val line = when (opening.runner) {
        RunnerId.HERDR -> when (opening.outcome) {
            RunnerOutcome.OPENED -> "opened $path in Herdr with $agent (pane $handle)"
            RunnerOutcome.STARTED_AGENT -> "started $agent in $path's open Herdr workspace (pane $handle)"
            RunnerOutcome.FOCUSED -> "focused $path in Herdr (already open, pane $handle)"
            RunnerOutcome.ALREADY_OPEN -> "$path is already open in Herdr with its agent running (pane $handle)"
        }
        RunnerId.ORCA -> when (opening.outcome) {
            RunnerOutcome.OPENED, RunnerOutcome.STARTED_AGENT -> "opened $path in Orca with $agent (terminal $handle)"
            RunnerOutcome.FOCUSED -> "focused $path's running agent in Orca (terminal $handle)"
            RunnerOutcome.ALREADY_OPEN -> "$path is already open in Orca with its agent running (terminal $handle)"
        }
        RunnerId.HERDR_APP -> when (opening.outcome) {
            RunnerOutcome.OPENED -> "opened $path in the Herdr app with $agent (terminal $handle)"
            RunnerOutcome.STARTED_AGENT -> "started $agent in $path's open Herdr app space (terminal $handle)"
            RunnerOutcome.FOCUSED -> "focused $path's running agent in the Herdr app (terminal $handle)"
            RunnerOutcome.ALREADY_OPEN -> "$path is already open in the Herdr app with its agent running (terminal $handle)"
        }
    }
    val named = if (opening.sessionName == null) line else "$line as session ${opening.sessionName}"
    val device = opening.physicalDevice ?: opening.emulator ?: opening.simulator
    return if (device == null) named else "$named, with $device in its emulator view"
}

internal fun skippedDevicesLine(target: String, opening: RunnerOpening): String? =
    if (opening.devicesSkipped) {
        "taxilane: didn't show ${printable(target)}'s devices in Orca: its simulator is booted while an emulator runs or a physical device is held, " +
            "and Orca would shut the simulator down to show the other one"
    } else {
        null
    }
