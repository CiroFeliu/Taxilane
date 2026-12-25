package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.ClaudeSessionRegistry
import dev.taxilane.domain.io.HerdrClient
import dev.taxilane.domain.model.AGENT_START_SECONDS
import dev.taxilane.domain.model.HerdrOpening
import dev.taxilane.domain.model.FolderCommand
import dev.taxilane.domain.model.HerdrPane
import dev.taxilane.domain.model.HerdrPaneChoice
import dev.taxilane.domain.model.HerdrShellDirectory
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.HerdrOutcome
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.sameDirectory
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class HerdrAgentLauncher(
    private val herdr: HerdrClient,
    private val timeout: Duration = AGENT_START_SECONDS.seconds,
    registry: ClaudeSessionRegistry? = null,
    isClaudeProcessAlive: (Long) -> Boolean = ::isLiveClaudeProcess,
    private val usesPowerShell: Boolean = HostOs.current().isWindows,
    val takesFocus: Boolean = true,
) {
    private val naming = ClaudeSessionNaming(registry, isClaudeProcessAlive, timeout, POLL_INTERVAL)

    suspend fun useLiveAgent(workspaceId: String, folder: String? = null, expectedName: String? = null): HerdrOpening? {
        val live = herdr.listPanes(workspaceId).filter { it.hasLiveAgent }
        val first = live.firstOrNull() ?: return null
        val claude = live.filter { it.agent == CLAUDE }
        val (pane, sessionName) = folder?.let { sessionPane(first, claude, it, expectedName) } ?: (first to null)
        if (takesFocus) herdr.focusAgent(pane.paneId)
        return HerdrOpening(if (takesFocus) HerdrOutcome.FOCUSED else HerdrOutcome.ALREADY_OPEN, pane.paneId, pane.agent, sessionName)
    }

    private suspend fun sessionPane(first: HerdrPane, claude: List<HerdrPane>, folder: String, expectedName: String?): Pair<HerdrPane, String?>? {
        if (claude.isEmpty()) return null
        val sessions = naming.preferredSessions(folder, expectedName)
        if (sessions.isEmpty()) return null
        val pids = claude.associateWith { herdr.paneProcesses(it.paneId)?.foregroundPids.orEmpty() }
        val tied = sessions.firstNotNullOfOrNull { (session, name) ->
            claude.firstOrNull { session.pid in pids.getValue(it) }?.let { it to name }
        }
        val unchecked = pids.values.all { it.isEmpty() }
        return tied ?: (first to sessions.singleOrNull()?.let { (_, name) -> name.takeIf { unchecked && first.agent == CLAUDE && claude.size == 1 } })
    }

    suspend fun paneForAgent(workspaceId: String, folder: String): HerdrPaneChoice {
        val pane = herdr.listPanes(workspaceId).singleOrNull() ?: return HerdrPaneChoice.Split
        if (pane.hasLiveAgent || pane.directory?.let { sameDirectory(it, folder) } == false) return HerdrPaneChoice.Split
        val processes = herdr.paneProcesses(pane.paneId)?.takeIf { it.atPrompt && !personIsIn(workspaceId, pane.paneId) } ?: return HerdrPaneChoice.Split
        return when (val shell = processes.shellDirectory) {
            HerdrShellDirectory.Unknown -> if (pane.directory == null) HerdrPaneChoice.Split else HerdrPaneChoice.Reuse(pane.paneId)
            HerdrShellDirectory.Lost -> HerdrPaneChoice.Replace(pane.paneId)
            is HerdrShellDirectory.At ->
                if (sameDirectory(shell.path, folder)) HerdrPaneChoice.Reuse(pane.paneId) else HerdrPaneChoice.Replace(pane.paneId)
        }
    }

    suspend fun closeReplacedPane(workspaceId: String, paneId: String) {
        if (!personIsIn(workspaceId, paneId)) herdr.closePane(paneId)
    }

    private suspend fun personIsIn(workspaceId: String, paneId: String): Boolean =
        !takesFocus && herdr.listPanes(workspaceId).any { it.paneId == paneId && it.focused }

    suspend fun launch(
        workspaceId: String,
        paneId: String,
        command: String,
        agent: String,
        outcome: HerdrOutcome,
        sessionName: String? = null,
        folder: String? = null,
    ): HerdrOpening {
        val name = naming.freeName(command, sessionName)
        val named = naming.named(command, name)
        herdr.runInPane(paneId, if (folder == null) named else inFolder(folder, named))
        withTimeoutOrNull(timeout) {
            while (!hasLiveAgent(workspaceId, paneId)) delay(POLL_INTERVAL)
        } ?: throw WorktreeError.HerdrAgentNotStarted(paneId, named, folder?.takeIf { shellLostFolder(paneId) })
        val confirmed = if (name != null && folder != null) naming.awaitSession(name, folder) else null
        return HerdrOpening(outcome, paneId, agent, confirmed)
    }

    private fun inFolder(folder: String, command: String): String =
        if (usesPowerShell) FolderCommand.powershell(folder, command) else FolderCommand.posix(folder, command)

    private suspend fun shellLostFolder(paneId: String): Boolean =
        herdr.readPane(paneId)?.contains(LOST_FOLDER_OUTPUT, ignoreCase = true) == true

    private suspend fun hasLiveAgent(workspaceId: String, paneId: String): Boolean =
        herdr.listPanes(workspaceId).any { it.paneId == paneId && it.hasLiveAgent }

    private companion object {
        val POLL_INTERVAL = 500.milliseconds
        const val CLAUDE = "claude"
        const val LOST_FOLDER_OUTPUT = "current directory no longer exists"
    }
}
