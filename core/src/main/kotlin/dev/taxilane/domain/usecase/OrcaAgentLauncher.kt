package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.OrcaClient
import dev.taxilane.domain.model.AGENT_START_SECONDS
import dev.taxilane.domain.model.ClaudeSession
import dev.taxilane.domain.model.OrcaOpening
import dev.taxilane.domain.model.OrcaOutcome
import dev.taxilane.domain.model.OrcaRepo
import dev.taxilane.domain.model.OrcaTerminal
import dev.taxilane.domain.model.OrcaWorkspace
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.sameDirectory
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class OrcaAgentLauncher(
    private val orca: OrcaClient,
    private val naming: ClaudeSessionNaming = ClaudeSessionNaming(),
    private val samePath: (String, String) -> Boolean = ::sameDirectory,
    private val timeout: Duration = AGENT_START_SECONDS.seconds,
    private val pollInterval: Duration = 500.milliseconds,
) {
    suspend fun ensureRunning() {
        if (orca.status().running) return
        orca.start()
        if (!orca.status().running) throw WorktreeError.OrcaNotStarted
    }

    suspend fun registeredRepo(path: String): OrcaRepo =
        orca.repos().firstOrNull { samePath(it.path, path) } ?: orca.addRepo(path)

    suspend fun focusLiveAgent(workspace: OrcaWorkspace, folder: String, sessionName: String): OrcaOpening? {
        val terminals = orca.terminals(workspace)
        val live = terminals.mapNotNull { terminal -> orca.terminalAgent(terminal.handle)?.let { terminal.handle to it } }
        val (firstHandle, firstAgent) = live.firstOrNull() ?: return focusUnreportedClaude(terminals, folder, sessionName)
        val claude = live.filter { it.second == CLAUDE }.map { it.first }
        val (handle, name) = sessionTerminal(firstHandle, firstAgent == CLAUDE, claude, folder, sessionName)
        orca.switchTo(handle)
        orca.raiseWindow()
        return OrcaOpening(OrcaOutcome.FOCUSED, handle, if (handle == firstHandle) firstAgent else CLAUDE, name)
    }

    private suspend fun sessionTerminal(
        firstHandle: String,
        firstIsClaude: Boolean,
        claude: List<String>,
        folder: String,
        sessionName: String,
    ): Pair<String, String?> {
        if (claude.isEmpty()) return firstHandle to null
        val sessions = naming.preferredSessions(folder, sessionName).map { (session, name) -> naming.terminalOf(session) to name }
        val tied = sessions.firstNotNullOfOrNull { (handle, name) -> handle?.takeIf { it in claude }?.let { it to name } }
        val unchecked = sessions.all { it.first == null }
        return tied ?: (firstHandle to sessions.singleOrNull()?.let { (_, name) -> name.takeIf { unchecked && firstIsClaude && claude.size == 1 } })
    }

    private suspend fun focusUnreportedClaude(terminals: List<OrcaTerminal>, folder: String, sessionName: String): OrcaOpening? {
        if (terminals.isEmpty()) return null
        val handles = terminals.map { it.handle }.toSet()
        val sessions = naming.liveSessionsIn(folder)
            .sortedWith(compareByDescending<ClaudeSession> { it.name == sessionName }.thenByDescending { it.startedAt ?: Long.MIN_VALUE })
        val (session, handle) = sessions.firstNotNullOfOrNull { session ->
            naming.terminalOf(session)?.takeIf { it in handles }?.let { session to it }
        } ?: return null
        orca.switchTo(handle)
        orca.raiseWindow()
        return OrcaOpening(OrcaOutcome.FOCUSED, handle, CLAUDE, session.name)
    }

    suspend fun start(
        workspace: OrcaWorkspace,
        folder: String,
        command: String,
        agentName: String,
        sessionName: String,
        line: (String) -> String = { it },
    ): OrcaOpening {
        val name = naming.freeName(command, sessionName)
        val commandLine = line(naming.named(command, name))
        val terminal = orca.createTerminal(workspace, name ?: agentName, commandLine, focus = true)
        withTimeoutOrNull(timeout) {
            while (!started(terminal.handle, folder, name)) delay(pollInterval)
        } ?: throw WorktreeError.OrcaAgentNotStarted(terminal.handle, commandLine)
        orca.raiseWindow()
        val confirmed = name?.let { naming.awaitSession(it, folder) }
        return OrcaOpening(OrcaOutcome.STARTED_AGENT, terminal.handle, agentName, confirmed)
    }

    private suspend fun started(handle: String, folder: String, name: String?): Boolean {
        if (orca.terminalAgent(handle) != null) return true
        val sessions = naming.liveSessionsIn(folder)
        if (name != null && sessions.any { it.name == name }) return true
        return sessions.any { naming.terminalOf(it) == handle }
    }

    private companion object {
        const val CLAUDE = "claude"
    }
}
