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

data class HerdrHookReport(
    val paneId: String,
    val sessionId: String?,
    val state: AgentState?,
    val claudePid: Long?,
    val sequence: Long,
    val permissionPrompt: Boolean = false,
    val backgroundAgents: Boolean = false,
    val idlePrompt: Boolean = false,
)

class HerdrAgentStateReporter(
    private val herdr: HerdrClient,
    private val language: () -> AppLanguage,
    private val claims: HerdrWatchClaims,
    private val backgroundShells: suspend (Long) -> Boolean?,
) {

    suspend fun report(hook: HerdrHookReport) {
        if (!herdr.isInstalled()) return
        val agents = read { herdr.listAgents() }.orEmpty()
        val paneId = targetPane(agents, hook)?.takeUnless { hook.idlePrompt && showsBackground(agents, it) } ?: return
        val state = hook.state
        if (state == null) send { herdr.clearPaneMetadata(paneId, hook.sequence) } else show(paneId, state, hook)
    }

    private fun showsBackground(agents: List<HerdrAgent>, paneId: String): Boolean {
        val background = metadata(paneId, AgentState.BACKGROUND, sequence = 0).displayAgent
        return agents.any { it.paneId == paneId && it.displayAgent == background }
    }

    private suspend fun show(paneId: String, state: AgentState, hook: HerdrHookReport) {
        val background = state == AgentState.DONE && (hook.backgroundAgents || hook.claudePid?.let { backgroundShells(it) } == true)
        val shown = if (background) AgentState.BACKGROUND else state
        val reported = metadata(paneId, shown, hook.sequence)
        val watch = watchFor(shown, hook)
        if (send { herdr.reportPaneMetadata(reported) } && watch != null) settle(reported, hook.sessionId, watch)
    }

    private suspend fun shellsEnded(claudePid: Long?): Boolean = claudePid == null || backgroundShells(claudePid) == false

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

    private class AnswerWatch(private val permissionPrompt: Boolean) : Watch {
        private var blocked = false
        private var workingChecks = 0
        override val next: AgentState = AgentState.WORKING

        override suspend fun ended(pane: HerdrAgent): Boolean {
            blocked = blocked || pane.state == AgentState.BLOCKED
            workingChecks = if (pane.state == AgentState.WORKING) workingChecks + 1 else 0
            val resolved = blocked || (permissionPrompt && workingChecks >= SETTLED_CHECKS)
            return pane.state != AgentState.BLOCKED && (pane.state != AgentState.WORKING || resolved)
        }
    }

    private inner class BackgroundWatch(private val claudePid: Long?, private val agents: Boolean) : Watch {
        private var quietChecks = 0
        override val next: AgentState = AgentState.DONE

        override suspend fun ended(pane: HerdrAgent): Boolean {
            quietChecks = if (pane.state == AgentState.IDLE || pane.state == AgentState.DONE) quietChecks + 1 else 0
            return (!agents || quietChecks >= SETTLED_CHECKS) && shellsEnded(claudePid)
        }
    }

    private fun watchFor(shown: AgentState, hook: HerdrHookReport): Watch? = when (shown) {
        AgentState.BLOCKED -> AnswerWatch(hook.permissionPrompt)
        AgentState.BACKGROUND -> BackgroundWatch(hook.claudePid, hook.backgroundAgents)
        else -> null
    }

    private suspend fun settle(reported: HerdrPaneMetadata, sessionId: String?, watch: Watch) {
        val watched = sessionId ?: reported.paneId
        claims.claim(watched, reported.sequence)
        var outcome: Outcome = Outcome.Waiting
        var checks = 0
        while (outcome == Outcome.Waiting && checks++ < MAX_CHECKS) {
            delay(CHECK_INTERVAL_MILLIS)
            outcome = if (claims.hasNewer(watched, reported.sequence)) Outcome.Stopped else check(reported, sessionId, watch)
        }
        claims.release(watched, reported.sequence)
        val ended = (outcome as? Outcome.Ended)?.takeUnless { claims.hasNewer(watched, reported.sequence) } ?: return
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
        const val SETTLED_CHECKS = 2
    }
}

private fun locate(agents: List<HerdrAgent>, paneId: String, sessionId: String?): HerdrAgent? =
    agents.firstOrNull { sessionId != null && it.sessionId == sessionId } ?: agents.firstOrNull { it.paneId == paneId }
