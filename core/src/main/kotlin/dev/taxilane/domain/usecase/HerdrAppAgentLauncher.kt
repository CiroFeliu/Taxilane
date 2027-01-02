package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.HerdrAppClient
import dev.taxilane.domain.model.EnvironmentCommand
import dev.taxilane.domain.model.HERDR_APP_START_SECONDS
import dev.taxilane.domain.model.HerdrAppError
import dev.taxilane.domain.model.HerdrAppTerminal
import dev.taxilane.domain.model.RunnerClosed
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.RunnerOpening
import dev.taxilane.domain.model.RunnerOutcome
import dev.taxilane.domain.model.hasCheckoutBetween
import dev.taxilane.domain.model.insideFolder
import dev.taxilane.domain.model.runSuspendCatching
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class HerdrAppAgentLauncher(
    private val app: HerdrAppClient,
    private val naming: ClaudeSessionNaming,
    private val usesPowerShell: Boolean,
    private val timeout: Duration,
    val takesFocus: Boolean,
    private val hasGitEntry: (String) -> Boolean,
    private val canonical: (String) -> String,
    private val inside: (String, String) -> Boolean = ::insideFolder,
    private val startTimeout: Duration = HERDR_APP_START_SECONDS.seconds,
    private val pollInterval: Duration = 500.milliseconds,
) {
    suspend fun ensureWindow() {
        if (!app.isInstalled()) throw HerdrAppError.NotInstalled
        if (!app.windowRunning()) startWindow()
    }

    suspend fun closedFailure(): Throwable? =
        if (takesFocus) null else runSuspendCatching { ensureWindow() }.exceptionOrNull()

    private suspend fun startWindow() {
        if (!takesFocus) throw RunnerClosed(RunnerId.HERDR_APP)
        app.startWindow()
        withTimeoutOrNull(startTimeout) {
            while (!app.windowRunning()) delay(pollInterval)
        } ?: throw HerdrAppError.NotStarted
    }

    suspend fun terminalsIn(folder: String, exact: Boolean): List<HerdrAppTerminal> =
        app.terminals().filter { it.shownInApp && matches(it.folder, folder, exact) }

    suspend fun useLiveAgent(terminals: List<HerdrAppTerminal>, folder: String, sessionName: String, preferred: String? = null): RunnerOpening? {
        val live = terminals.filter { it.hasLiveAgent }
        val terminal = live.firstOrNull { it.address == preferred } ?: live.firstOrNull { inside(folder, it.folder) } ?: live.firstOrNull() ?: return null
        if (takesFocus) app.focusAgent(terminal.address)
        val session = if (live.size == 1 && terminal.agent == CLAUDE) naming.preferredSessions(terminal.folder, sessionName).singleOrNull()?.second else null
        return RunnerOpening(RunnerId.HERDR_APP, if (takesFocus) RunnerOutcome.FOCUSED else RunnerOutcome.ALREADY_OPEN, terminal.address, terminal.agent, session)
    }

    suspend fun spaceOf(terminals: List<HerdrAppTerminal>, folder: String, exact: Boolean): String? {
        val addresses = terminals.map { it.address }.toSet()
        val spaces = app.spaces()
        val own = spaces.firstOrNull { space -> space.folder?.let { matches(it, folder, exact) && inside(folder, it) } == true }
            ?: spaces.firstOrNull { space -> space.folder?.let { matches(it, folder, exact) } == true }
        return (own ?: spaces.firstOrNull { space -> space.terminals.any { it in addresses } })?.id
    }

    private fun matches(path: String, folder: String, exact: Boolean): Boolean =
        inside(path, folder) && if (exact) inside(folder, path) else !hasCheckoutBetween(canonical(path), { inside(folder, it) }, hasGitEntry)

    suspend fun start(
        folder: String,
        space: String?,
        spaceName: String,
        command: String,
        agentName: String,
        sessionName: String,
        variables: List<Pair<String, String>> = emptyList(),
    ): RunnerOpening {
        val name = naming.freeName(command, sessionName)
        val named = naming.named(command, name)
        val earlier = naming.liveSessionsIn(folder).map { it.pid }.toSet()
        val line = if (usesPowerShell) EnvironmentCommand.powershell(variables, named) else EnvironmentCommand.posix(variables, named)
        val argv = if (usesPowerShell) listOf("powershell.exe", "-NoExit", "-Command", line) else listOf("/bin/sh", "-c", line)
        val launch = if (space == null) app.newSpace(spaceName, folder, argv, takesFocus) else app.newTab(space, folder, argv, takesFocus)
        withTimeoutOrNull(timeout) {
            while (!started(launch.terminal, folder, name, earlier)) delay(pollInterval)
        } ?: throw HerdrAppError.AgentNotStarted(launch.terminal, line)
        val confirmed = name?.let { naming.awaitSession(it, folder) }
        val outcome = if (space == null) RunnerOutcome.OPENED else RunnerOutcome.STARTED_AGENT
        return RunnerOpening(RunnerId.HERDR_APP, outcome, launch.terminal, agentName, confirmed)
    }

    private suspend fun started(terminal: String, folder: String, name: String?, earlier: Set<Long>): Boolean {
        if (app.terminals().any { it.address == terminal && it.hasLiveAgent }) return true
        val sessions = naming.liveSessionsIn(folder)
        return if (name != null) sessions.any { it.name == name } else sessions.any { it.pid !in earlier }
    }

    private companion object {
        const val CLAUDE = "claude"
    }
}
