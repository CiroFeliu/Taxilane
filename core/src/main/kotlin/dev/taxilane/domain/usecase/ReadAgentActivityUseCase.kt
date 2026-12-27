package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.AgentSessionStore
import dev.taxilane.domain.model.AgentSessionRecord
import dev.taxilane.domain.model.AgentState

class ReadAgentActivityUseCase(
    private val sessionStore: AgentSessionStore,
    private val isAlive: (Long) -> Boolean = { pid -> ProcessHandle.of(pid).isPresent },
    private val now: () -> Long = System::currentTimeMillis,
) {
    operator fun invoke(worktreePath: String): AgentState? =
        sessionStore.list(worktreePath)
            .filter(::isLive)
            .map(sessionStore::stateNow)
            .map { if (it == AgentState.BACKGROUND) AgentState.DONE else it }
            .minByOrNull { PRECEDENCE.indexOf(it) }

    fun stateOf(record: AgentSessionRecord): AgentState? = record.takeIf(::isLive)?.let(sessionStore::stateNow)

    private fun isLive(record: AgentSessionRecord): Boolean =
        record.pid?.let(isAlive) ?: (now() - record.updatedAt < UNKNOWN_PID_MAX_AGE_MILLIS)

    private companion object {
        const val UNKNOWN_PID_MAX_AGE_MILLIS = 12 * 60 * 60 * 1_000L
        private val PRECEDENCE = listOf(AgentState.WORKING, AgentState.BLOCKED, AgentState.DONE, AgentState.IDLE)
    }
}
