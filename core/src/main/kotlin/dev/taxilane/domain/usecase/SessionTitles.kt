package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.HerdrClient
import dev.taxilane.domain.io.OrcaClient
import dev.taxilane.domain.model.OrcaWorkspace
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.runSuspendCatching
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

internal class SessionTitles(private val herdr: HerdrClient, private val orca: OrcaClient, private val now: () -> Long) {

    private var tabs = emptyMap<String, String>()
    private var tabsRetryAt = 0L
    private var terminals = emptyMap<OrcaWorkspace, Map<String, String>>()
    private var terminalsRetryAt = 0L

    suspend fun fill(agents: Map<String, List<RunningAgent>>): Map<String, List<RunningAgent>> {
        val shared = agents.values.filter { it.size > 1 }.flatten()
        coroutineScope {
            if (shared.any { it.details.herdrTabId != null }) launch { readTabs() }
            val workspaces = shared.mapNotNull { it.details.orcaPane?.workspace }.toSet()
            if (workspaces.isNotEmpty()) launch { readTerminals(workspaces) }
        }
        return agents.mapValues { (_, running) -> if (running.size > 1) running.map { titled(it, running) } else running }
    }

    private suspend fun readTabs() {
        if (now() < tabsRetryAt) return
        val read = withinLimit { herdr.listTabs() }
        if (read == null) tabsRetryAt = now() + BACK_OFF_MILLIS else tabs = read.associate { it.id to it.label }
    }

    private suspend fun readTerminals(workspaces: Set<OrcaWorkspace>) {
        if (now() < terminalsRetryAt) return
        val read = coroutineScope { workspaces.map { async { it to withinLimit { orca.terminals(it) } } }.awaitAll() }
        if (read.any { it.second == null }) terminalsRetryAt = now() + BACK_OFF_MILLIS
        terminals = terminals + read.mapNotNull { (workspace, listed) ->
            listed?.let { workspace to it.mapNotNull { terminal -> terminal.paneKey?.let { key -> key to terminal.title.orEmpty().trim() } }.toMap() }
        }
    }

    private suspend fun <T : Any> withinLimit(read: suspend () -> T): T? =
        withTimeoutOrNull(TIMEOUT_MILLIS) { runSuspendCatching { read() }.getOrNull() }

    private fun titled(agent: RunningAgent, running: List<RunningAgent>): RunningAgent {
        val claudeName = agent.sessions.firstOrNull()?.name.takeUnless { agent.details.guessed }
        val shown = ownTitle(agent, agent.details.terminalTitle)
        val title = tabTitle(agent, running, claudeName ?: shown) ?: shown ?: ownTitle(agent, orcaTitle(agent)) ?: claudeName
        return agent.copy(details = agent.details.copy(title = title))
    }

    private fun tabTitle(agent: RunningAgent, running: List<RunningAgent>, own: String?): String? {
        val tab = agent.details.herdrTabId
        val title = tabs[tab]?.takeUnless { label -> label.all(Char::isDigit) } ?: return null
        val isShared = running.count { it.details.herdrTabId == tab } > 1
        return if (isShared) listOfNotNull(title, own).joinToString(" · ") else title
    }

    private fun orcaTitle(agent: RunningAgent): String? =
        agent.details.orcaPane?.let { terminals[it.workspace]?.get(it.key) }

    private fun ownTitle(agent: RunningAgent, title: String?): String? {
        val own = title.orEmpty().replace(STATE_SYMBOL, "")
        return own.takeUnless { it.isEmpty() || GENERIC_TITLE.matches(it) || it.equals(agent.name, ignoreCase = true) }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 2_000L
        const val BACK_OFF_MILLIS = 30_000L
        private val STATE_SYMBOL = Regex("""^[^\p{L}\p{N}\s]\s+""")
        private val GENERIC_TITLE = Regex("""claude code|terminal \d+""", RegexOption.IGNORE_CASE)
    }
}
