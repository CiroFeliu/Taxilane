package dev.taxilane.cli

import dev.taxilane.cli.TaxilaneCli.Companion.formatDuration
import dev.taxilane.domain.model.DaemonKeptReason
import dev.taxilane.domain.model.DaemonState
import java.time.Duration
import java.time.Instant

internal fun daemonStateDetail(state: DaemonState, now: Instant): String? = when (state) {
    DaemonState.Busy -> "state=busy"
    is DaemonState.Held -> if (state.sessionEnded) "state=held  session=ended" else "state=held"
    is DaemonState.Idle -> "state=idle  idle-for=${formatDuration(Duration.between(state.since, now))}"
    DaemonState.Unknown -> "state=unknown"
    DaemonState.Untracked -> null
}

internal val DaemonKeptReason.label: String
    get() = when (this) {
        DaemonKeptReason.BUSY -> "busy"
        DaemonKeptReason.HELD -> "held by a task that never ends"
        DaemonKeptReason.STATE_UNKNOWN -> "state unknown"
        DaemonKeptReason.BUILD_RUNNING -> "a Gradle build is running"
    }
