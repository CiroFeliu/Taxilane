package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.HerdrClient
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AgentStateLabels
import dev.taxilane.domain.model.AppLanguage
import dev.taxilane.domain.model.HerdrAgent
import dev.taxilane.domain.model.HerdrPaneMetadata
import dev.taxilane.domain.model.runSuspendCatching
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

data class HerdrHookReport(val paneId: String, val sessionId: String?, val state: AgentState?, val claudePid: Long?, val sequence: Long)

class HerdrAgentStateReporter(
    private val herdr: HerdrClient,
    private val language: () -> AppLanguage,
    private val backgroundShells: suspend (Long) -> Boolean?,
) {

    suspend fun report(hook: HerdrHookReport) {
        if (!herdr.isInstalled()) return
        val paneId = targetPane(read { herdr.listAgents() }.orEmpty(), hook) ?: return
        val state = hook.state
        if (state == null) send { herdr.clearPaneMetadata(paneId, hook.sequence) } else show(paneId, state, hook)
    }

    private suspend fun show(paneId: String, state: AgentState, hook: HerdrHookReport) {
        val claudePid = hook.claudePid
        val background = state == AgentState.DONE && claudePid != null && backgroundShells(claudePid) != false
        val shown = if (background) AgentState.BACKGROUND else state
        val reported = metadata(paneId, shown, hook.sequence)
        val watch = watchFor(shown, claudePid)
        if (send { herdr.reportPaneMetadata(reported) } && watch != null) settle(reported, hook.sessionId, watch)
    }

    private fun targetPane(agents: List<HerdrAgent>, hook: HerdrHookReport): String? {
        val session = hook.sessionId
        val bySession = agents.firstOrNull { session != null && it.sessionId == session }
        val otherSession = agents.firstOrNull { it.paneId == hook.paneId }?.sessionId.let { it != null && it != hook.sessionId }
        return when {
            bySession != null -> bySession.paneId
            otherSession -> null
            else -> hook.paneId
        }
    }

    private interface Watch {
        val next: AgentState

        suspend fun ended(pane: HerdrAgent): Boolean
    }

    private class AnswerWatch : Watch {
        private var blocked = false
        override val next: AgentState = AgentState.WORKING

        override suspend fun ended(pane: HerdrAgent): Boolean {
            blocked = blocked || pane.state == AgentState.BLOCKED
            return pane.state != AgentState.BLOCKED && (pane.state != AgentState.WORKING || blocked)
        }
    }

    private inner class ShellsWatch(private val owner: Long) : Watch {
        override val next: AgentState = AgentState.DONE

        override suspend fun ended(pane: HerdrAgent): Boolean = backgroundShells(owner) == false
    }

    private fun watchFor(shown: AgentState, claudePid: Long?): Watch? {
        val owner = claudePid?.takeIf { shown == AgentState.BACKGROUND }
        return when {
            shown == AgentState.BLOCKED -> AnswerWatch()
            owner != null -> ShellsWatch(owner)
            else -> null
        }
    }

    private suspend fun settle(reported: HerdrPaneMetadata, sessionId: String?, watch: Watch) {
        var outcome: Outcome = Outcome.Waiting
        var checks = 0
        while (outcome == Outcome.Waiting && checks++ < MAX_CHECKS) {
            delay(CHECK_INTERVAL_MILLIS)
            outcome = check(reported, sessionId, watch)
        }
        val ended = outcome as? Outcome.Ended ?: return
        val paneId = ended.paneId
        val sequence = reported.sequence + 1
        send { herdr.reportPaneMetadata(metadata(paneId, watch.next, sequence)) }
    }

    private suspend fun check(reported: HerdrPaneMetadata, sessionId: String?, watch: Watch): Outcome {
        val agents = read { herdr.listAgents() } ?: return Outcome.Waiting
        val pane = locate(agents, reported.paneId, sessionId)
        return when {
            pane == null || pane.displayAgent != reported.displayAgent -> Outcome.Stopped
            watch.ended(pane) -> Outcome.Ended(pane.paneId)
            else -> Outcome.Waiting
        }
    }

    private sealed interface Outcome {
        data object Waiting : Outcome

        data object Stopped : Outcome

        data class Ended(val paneId: String) : Outcome
    }

    private fun locate(agents: List<HerdrAgent>, paneId: String, sessionId: String?): HerdrAgent? =
        agents.firstOrNull { sessionId != null && it.sessionId == sessionId } ?: agents.firstOrNull { it.paneId == paneId }

    private fun metadata(paneId: String, state: AgentState, sequence: Long) =
        if (state == AgentState.WORKING) {
            HerdrPaneMetadata.translated(paneId, CLAUDE, sequence, language())
        } else {
            HerdrPaneMetadata(paneId, CLAUDE, AgentStateLabels.of(state, language()), sequence)
        }

    private suspend fun send(report: suspend () -> Unit): Boolean = read(report) != null

    private suspend fun <T> read(call: suspend () -> T): T? =
        runSuspendCatching { withTimeoutOrNull(TIMEOUT_MILLIS) { call() } }.getOrNull()

    private companion object {
        const val CLAUDE = "claude"
        const val TIMEOUT_MILLIS = 5_000L
        const val CHECK_INTERVAL_MILLIS = 5_000L
        const val MAX_CHECKS = 8_640
    }
}
