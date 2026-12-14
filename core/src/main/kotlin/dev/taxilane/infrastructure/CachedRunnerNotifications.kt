package dev.taxilane.infrastructure

import dev.taxilane.domain.io.RunnerNotificationSource
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.RunnerNotifications
import kotlinx.coroutines.withTimeoutOrNull

class CachedRunnerNotifications(
    private val herdrNotifiesOnDesktop: () -> Boolean,
    private val orcaNotifiedStates: suspend () -> Set<AgentState>,
    private val herdrAppWindowRunning: suspend () -> Boolean,
    private val herdrAppAlertsOn: () -> Boolean,
    private val now: () -> Long = System::currentTimeMillis,
) : RunnerNotificationSource {
    private var cached: RunnerNotifications? = null
    private var readAt = 0L
    private var herdrApp: Set<AgentState> = emptySet()
    private var herdrAppReadAt: Long? = null

    override suspend fun read(): RunnerNotifications {
        val settings = cached?.takeIf { now() - readAt < CACHE_MILLIS } ?: readSettings()
        return settings.copy(herdrApp = herdrAppStates())
    }

    private suspend fun readSettings(): RunnerNotifications {
        val herdr = if (herdrNotifiesOnDesktop()) RunnerNotifications.STOPPED_STATES else emptySet()
        return RunnerNotifications(herdr = herdr, orca = orcaNotifiedStates()).also {
            cached = it
            readAt = now()
        }
    }

    private suspend fun herdrAppStates(): Set<AgentState> {
        val last = herdrAppReadAt
        if (last != null && now() - last < WINDOW_CACHE_MILLIS) return herdrApp
        val notifies = withTimeoutOrNull(WINDOW_TIMEOUT_MILLIS) { herdrAppWindowRunning() } == true && herdrAppAlertsOn()
        herdrApp = if (notifies) RunnerNotifications.STOPPED_STATES else emptySet()
        herdrAppReadAt = now()
        return herdrApp
    }

    private companion object {
        const val CACHE_MILLIS = 60_000L
        const val WINDOW_CACHE_MILLIS = 5_000L
        const val WINDOW_TIMEOUT_MILLIS = 5_000L
    }
}
