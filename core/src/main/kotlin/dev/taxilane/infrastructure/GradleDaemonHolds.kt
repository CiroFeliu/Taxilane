package dev.taxilane.infrastructure

import dev.taxilane.domain.model.DaemonState
import dev.taxilane.domain.model.GradleClient
import dev.taxilane.domain.model.requestsNeverEndingTask

internal fun parseListeningPort(lsofOutput: String): Int? =
    lsofOutput.lineSequence().firstOrNull { it.startsWith("n") }.orEmpty().substringAfterLast(':').toIntOrNull()

internal fun heldOrRecorded(recorded: DaemonState, client: GradleClient?): DaemonState =
    if (recorded == DaemonState.Busy && client != null && requestsNeverEndingTask(client.tasks)) {
        DaemonState.Held(sessionEnded = client.orphaned)
    } else {
        recorded
    }
