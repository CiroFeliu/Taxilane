package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.AgentSessionStore
import dev.taxilane.domain.io.ClaudeSessionRegistry
import dev.taxilane.domain.io.HerdrClient
import dev.taxilane.domain.model.AgentSessionRecord
import dev.taxilane.domain.model.BackgroundShell
import dev.taxilane.domain.model.HerdrAgent
import dev.taxilane.domain.model.HerdrAppTerminal
import dev.taxilane.domain.model.OrcaAgent
import dev.taxilane.domain.model.OrcaPane
import dev.taxilane.domain.model.OrcaWorkspace
import dev.taxilane.domain.model.OrcaWorktree
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AgentStateSource
import dev.taxilane.domain.model.ClaudeSession
import dev.taxilane.domain.model.ClaudeSessionRef
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.canonicalDirectory
import dev.taxilane.domain.model.withoutBackgroundMarker
import dev.taxilane.domain.model.normalizePath
import dev.taxilane.domain.model.parseLsofWorkingDirectories
import dev.taxilane.domain.model.runSuspendCatching
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeout
import java.io.File

class DetectRunningAgentsUseCase(
    private val executor: ShellCommandExecutor,
    private val herdr: HerdrClient? = null,
    private val sessionStore: AgentSessionStore? = null,
    private val transcriptModifiedAt: (String) -> Long? = ::fileModifiedAt,
    private val now: () -> Long = System::currentTimeMillis,
    private val hasGitEntry: (String) -> Boolean = { directory -> File(directory, ".git").exists() },
    private val claudeSessions: ClaudeSessionRegistry? = null,
    private val orca: OrcaWorktreeReader? = null,
    private val canonical: (String) -> String = ::canonicalDirectory,
    private val backgroundShells: ClaudeBackgroundShells = ClaudeBackgroundShells(executor),
    private val herdrApp: HerdrAppAgentReader? = null,
) {
    @Volatile
    private var herdrRetryAt = 0L

    suspend operator fun invoke(config: ProjectConfig, worktrees: List<Worktree>): Result<Map<String, List<RunningAgent>>> =
        invoke(listOf(AgentSearch(config.agents.map { it.agentCommand }, worktrees)))

    suspend operator fun invoke(searches: List<AgentSearch>): Result<Map<String, List<RunningAgent>>> =
        detect(searches, AgentDetection.NONE).mapCatching { detection ->
            val failure = detection.scanFailure
            if (failure != null && detection.agents.isEmpty()) throw failure
            detection.agents
        }

    suspend fun detectOnce(config: ProjectConfig, worktrees: List<Worktree>): AgentDetection =
        detectOnce(listOf(AgentSearch(config.agents.map { it.agentCommand }, worktrees)))

    suspend fun detectOnce(searches: List<AgentSearch>): AgentDetection =
        detect(searches, AgentDetection.NONE).orLast(AgentDetection.NONE)

    suspend fun detect(searches: List<AgentSearch>, last: AgentDetection): Result<AgentDetection> = runSuspendCatching {
        val worktrees = searches.flatMap { it.worktrees }
        if (worktrees.isEmpty()) return@runSuspendCatching AgentDetection(emptyMap(), last.processes, null)
        val exact = searches.filter { it.exact }.flatMap { it.worktrees }.map { normalizePath(it.path) }.toSet()
        val (scan, herdrAgents, runnerRows) = coroutineScope {
            val herdrAgents = async { readHerdrAgents() }
            val orcaWorktrees = async { orca?.read().orEmpty() }
            val appTerminals = async { herdrApp?.read().orEmpty() }
            val running = runSuspendCatching { runningAgents(searches) }
            val located = runSuspendCatching { locate(running.getOrThrow(), searches, worktrees, exact) }
            Triple(running to located, herdrAgents.await(), orcaWorktrees.await() to appTerminals.await())
        }
        val (running, located) = scan
        val processes = located.getOrElse { running.fold(last.processes::stillRunning) { last.processes } }
        val inWorktrees = processes.within(worktrees.map { it.path }.toSet())
        val sessions = registeredSessions(inWorktrees.claudePids, worktrees, exact)
        val merged = withRegistry(withSessionStates(inWorktrees, worktrees, discardStale = located.isSuccess), sessions)
            .mapValues { (_, detected) -> withoutUnknownClaudes(detected) }
            .let { merged -> mergeHerdr(merged, herdrAgents, worktrees, exact) }
            .let { merged -> mergeOrca(merged, runnerRows.first, worktrees) }
            .let { merged -> mergeHerdrApp(merged, runnerRows.second, worktrees, exact) }
            .let { merged -> withRegistryStates(merged, sessions) }
        val shells = shellsOfStopped(merged) ?: last.processes.shells
        val agents = withBackgroundShells(merged, shells).mapValues { (_, detected) -> detected.map { it.agent.copy(pid = it.pid, details = it.agent.details.copy(guessed = it.guessed)) } }
        AgentDetection(agents, processes.copy(shells = shells), located.exceptionOrNull())
    }

    private fun agentNames(search: AgentSearch): Set<String> = KNOWN_AGENTS + search.agentCommands.mapNotNull(::agentName)

    private suspend fun runningAgents(searches: List<AgentSearch>): List<Pair<String, String>> {
        val agentNames = searches.flatMap(::agentNames).toSet()
        return processes("-A").filter { (_, name) -> name in agentNames }
    }

    private suspend fun processes(scope: String): List<Pair<String, String>> =
        run("ps", scope, "-o", "pid=,comm=")
            .let(::parsePsExecutables)
            .map { (pid, executable) -> pid to executable.substringAfterLast('/') }

    private suspend fun locate(candidates: List<Pair<String, String>>, searches: List<AgentSearch>, worktrees: List<Worktree>, exact: Set<String>): AgentProcesses {
        if (candidates.isEmpty()) return AgentProcesses()
        val agentNamesByPath = searches.flatMap { search -> search.worktrees.map { it.path to agentNames(search) } }.toMap()
        val worktreeByPid = workingDirectories(candidates)
            .mapNotNull { (pid, cwd) -> attributedWorktree(cwd, worktrees, exact)?.let { pid to it.path } }
            .toMap()
        val agents = candidates
            .mapNotNull { (pid, name) -> worktreeByPid[pid]?.let { Triple(pid, name, it) } }
            .filter { (_, name, path) -> name in agentNamesByPath.getValue(path) }
            .groupBy({ it.third }, { (pid, name, _) -> DetectedAgent(RunningAgent(name), pid.toLongOrNull().takeIf { name == CLAUDE }) })
            .mapValues { (_, agents) -> agents.distinctBy { it.pid ?: it.agent.name } }
        return AgentProcesses(agents)
    }

    private suspend fun workingDirectories(candidates: List<Pair<String, String>>): List<Pair<String, String>> {
        val pids = candidates.map { it.first }
        val command = listOf("lsof", "-a", "-d", "cwd", "-F", "pcn", "-p", pids.joinToString(","))
        val result = executor.executeWithin(command, CommandTimeouts.LISTING)
        if (!result.isSuccess && result.exitCode != LSOF_SOME_NOT_FOUND) {
            throw WorktreeError.ProcessListingFailed(result.command, result.exitCode)
        }
        val requested = pids.toSet()
        val found = parseLsofWorkingDirectories(result.stdout).filter { (pid, _) -> pid in requested }
        if (found.isEmpty() && !result.isSuccess && processes("-x").any { it in candidates }) {
            throw WorktreeError.ProcessListingFailed(result.command, result.exitCode)
        }
        return found
    }

    private fun withSessionStates(scan: AgentProcesses, worktrees: List<Worktree>, discardStale: Boolean): Detected {
        val store = sessionStore ?: return scan.agents
        val claudeWorktrees = scan.agents.filterValues { agents -> agents.any { it.agent.name == CLAUDE } }.keys
        val records = worktrees.associate { worktree ->
            val sessions = runSuspendCatching { store.list(worktree.path) }.getOrDefault(emptyList()).associateWith { liveState(it, scan.claudePids, worktree.path in claudeWorktrees) }
            if (discardStale) sessions.filterValues { it == null }.keys.forEach { runSuspendCatching { store.remove(worktree.path, it.sessionId) } }
            worktree.path to sessions.mapNotNull { (record, state) -> state?.let { record to it } }
        }
        return scan.agents.mapValues { (path, agents) ->
            val live = records.getValue(path)
            val withRecords = agents.map { detected ->
                val own = live.filter { it.first.pid != null && it.first.pid == detected.pid }.maxByOrNull { it.first.updatedAt }
                if (detected.agent.name != CLAUDE || own == null) return@map detected
                withSessionState(detected, own.second).copy(sessionId = own.first.sessionId, known = true)
            }
            val withoutPid = live.filter { it.first.pid == null }.maxByOrNull { urgencyOf(it.second) }?.second
            val heir = withRecords.indexOfFirst { it.agent.name == CLAUDE && !it.known }
            if (withoutPid == null || heir < 0) withRecords else withRecords.toMutableList().also { it[heir] = withSessionState(it[heir], withoutPid) }
        }
    }

    private fun withSessionState(detected: DetectedAgent, state: AgentState): DetectedAgent =
        detected.copy(agent = detected.agent.copy(state = state, stateSource = AgentStateSource.CLAUDE_CODE))

    private fun withoutUnknownClaudes(agents: List<DetectedAgent>): List<DetectedAgent> {
        val first = agents.indexOfFirst { it.agent.name == CLAUDE && !it.known }
        return agents.filterIndexed { index, agent -> index == first || agent.agent.name != CLAUDE || agent.known }
    }

    private fun registeredSessions(claudePids: Set<Long>, worktrees: List<Worktree>, exact: Set<String>): Map<Pair<String, Long>, List<ClaudeSession>> {
        val registry = claudeSessions ?: return emptyMap()
        return runSuspendCatching { registry.list() }.getOrDefault(emptyList())
            .filter { it.pid in claudePids }
            .mapNotNull { session -> attributedWorktree(session.cwd, worktrees, exact)?.let { (it.path to session.pid) to session } }
            .groupBy({ it.first }, { it.second })
    }

    private fun withRegistry(agents: Detected, sessions: Map<Pair<String, Long>, List<ClaudeSession>>): Detected =
        eachClaude(agents, sessions) { detected, own ->
            val refs = own.mapNotNull { session -> session.name?.let { ClaudeSessionRef(it, session.pid) } }
                .sortedWith(compareBy(ClaudeSessionRef::name, ClaudeSessionRef::pid))
            val named = if (refs.isEmpty()) detected.agent else detected.agent.copy(sessions = refs)
            detected.copy(agent = named, sessionId = own.firstNotNullOfOrNull { it.sessionId } ?: detected.sessionId, known = true)
        }

    private fun withRegistryStates(agents: Detected, sessions: Map<Pair<String, Long>, List<ClaudeSession>>): Detected =
        eachClaude(agents, sessions) { detected, own ->
            if (detected.agent.state != null) return@eachClaude if (detected.guessed) detected else detected.copy(agent = detected.agent.withTimeFrom(own))
            val state = own.mapNotNull { it.state }.maxByOrNull(::urgencyOf) ?: return@eachClaude detected
            detected.copy(agent = detected.agent.copy(state = state, stateSource = AgentStateSource.CLAUDE_CODE).withTimeFrom(own))
        }

    private fun eachClaude(
        agents: Detected,
        sessions: Map<Pair<String, Long>, List<ClaudeSession>>,
        change: (DetectedAgent, List<ClaudeSession>) -> DetectedAgent,
    ): Detected {
        if (sessions.isEmpty()) return agents
        return agents.mapValues { (path, detected) ->
            detected.map { agent ->
                val own = agent.pid?.let { sessions[path to it] }
                if (agent.agent.name != CLAUDE || own == null) agent else change(agent, own)
            }
        }
    }

    private suspend fun shellsOfStopped(agents: Detected): Map<Long, List<BackgroundShell>>? =
        backgroundShells.of(agents.values.flatten().mapNotNull(::stoppedPid).toSet())

    private fun stoppedPid(agent: DetectedAgent): Long? =
        agent.takeIf { it.agent.name == CLAUDE && it.agent.state in TURN_ENDED && !it.guessed }?.pid

    private fun withBackgroundShells(agents: Detected, shells: Map<Long, List<BackgroundShell>>): Detected {
        if (shells.isEmpty()) return agents
        return agents.mapValues { (_, detected) ->
            detected.map { agent ->
                val inBackground = stoppedPid(agent)?.let { shells[it] }.orEmpty()
                if (inBackground.isEmpty()) agent else agent.copy(agent = agent.agent.copy(state = AgentState.BACKGROUND, backgroundShells = inBackground))
            }
        }
    }

    private fun liveState(record: AgentSessionRecord, claudePids: Set<Long>, hasClaudeProcess: Boolean): AgentState? {
        val live = record.pid?.let { it in claudePids } ?: (hasClaudeProcess && now() - record.updatedAt < UNKNOWN_PID_MAX_AGE_MILLIS)
        if (!live) return null
        val stopped = record.state.withoutBackgroundMarker()
        return if (stopped in setOf(AgentState.BLOCKED, AgentState.DONE) && transcriptWrittenAfter(record)) AgentState.WORKING else stopped
    }

    private fun transcriptWrittenAfter(record: AgentSessionRecord): Boolean {
        val modifiedAt = record.transcriptPath?.let(transcriptModifiedAt) ?: return false
        return modifiedAt > record.updatedAt + TRANSCRIPT_GRACE_MILLIS
    }

    private suspend fun readHerdrAgents(): List<HerdrAgent> {
        val client = herdr ?: return emptyList()
        if (now() < herdrRetryAt) return emptyList()
        return try {
            withTimeout(HERDR_TIMEOUT_MILLIS) { client.listAgents() }
        } catch (error: CancellationException) {
            if (error is TimeoutCancellationException) failHerdrRead() else throw error
        } catch (error: Exception) {
            failHerdrRead()
        }
    }

    private fun failHerdrRead(): List<HerdrAgent> {
        herdrRetryAt = now() + HERDR_BACK_OFF_MILLIS
        return emptyList()
    }

    private fun mergeHerdr(agents: Detected, herdrAgents: List<HerdrAgent>, worktrees: List<Worktree>, exact: Set<String>): Detected {
        if (herdrAgents.isEmpty()) return agents
        val herdrByPath = herdrAgents
            .mapNotNull { agent -> attributedWorktree(agent.directory, worktrees, exact)?.let { it.path to agent } }
            .groupBy({ it.first }, { it.second })
        return (agents.keys + herdrByPath.keys).associateWith { path ->
            val reports = herdrByPath[path].orEmpty().map { SessionReport(it.name, it.sessionId, it.state, it) }
            pairSessions(agents[path].orEmpty(), reports, ::withHerdrPane) { DetectedAgent(withHerdrPane(RunningAgent(it.name), it), sessionId = it.sessionId) }
        }
    }

    private fun withHerdrPane(detected: DetectedAgent, pane: HerdrAgent): DetectedAgent =
        detected.copy(agent = withHerdrPane(detected.agent, pane), sessionId = detected.sessionId ?: pane.sessionId)

    private fun withHerdrPane(agent: RunningAgent, pane: HerdrAgent): RunningAgent {
        val details = agent.details.copy(herdrTabId = pane.tabId, terminalTitle = pane.terminalTitle)
        val located = agent.copy(herdrPaneId = pane.paneId, focusedInRunner = pane.focused, details = details)
        return if (pane.state == null) located else located.copy(state = pane.state, stateSource = AgentStateSource.HERDR)
    }

    private fun mergeOrca(agents: Detected, orcaWorktrees: List<OrcaWorktree>, worktrees: List<Worktree>): Detected {
        if (orcaWorktrees.none { it.agents.isNotEmpty() }) return agents
        val pathsByCanonical = worktrees.associate { canonical(it.path) to it.path }
        val orcaByPath = orcaWorktrees
            .mapNotNull { row -> pathsByCanonical[canonical(row.path)]?.let { path -> path to row.agents.map { it to row.workspace } } }
            .filter { (_, rowAgents) -> rowAgents.isNotEmpty() }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, lists) -> lists.flatten() }
        return (agents.keys + orcaByPath.keys).associateWith { path ->
            val reports = orcaByPath[path].orEmpty().map { SessionReport(it.first.agent, null, it.first.state, it) }
            pairSessions(agents[path].orEmpty(), reports, { known, (orcaAgent, workspace) -> known.copy(agent = withOrcaState(known.agent, orcaAgent, workspace)) }) { (orcaAgent, workspace) ->
                DetectedAgent(withOrcaState(RunningAgent(orcaAgent.agent), orcaAgent, workspace))
            }
        }
    }

    private fun mergeHerdrApp(agents: Detected, terminals: List<HerdrAppTerminal>, worktrees: List<Worktree>, exact: Set<String>): Detected {
        if (terminals.isEmpty()) return agents
        val byCanonical = worktrees.map { it.copy(path = canonical(it.path)) to it.path }
        val canonicalExact = worktrees.filter { normalizePath(it.path) in exact }.map { normalizePath(canonical(it.path)) }.toSet()
        val appByPath = terminals.mapNotNull { terminal ->
            val owner = attributedWorktree(canonical(terminal.folder), byCanonical.map { it.first }, canonicalExact) ?: return@mapNotNull null
            byCanonical.first { it.first == owner }.second to terminal
        }.groupBy({ it.first }, { it.second })
        return (agents.keys + appByPath.keys).associateWith { path ->
            val reports = appByPath[path].orEmpty().map { SessionReport(it.agent ?: APP_AGENT, null, it.state, it) }
            pairSessions(agents[path].orEmpty(), reports, { known, terminal -> known.copy(agent = withHerdrAppTerminal(known.agent, terminal)) }) {
                DetectedAgent(RunningAgent(it.agent ?: APP_AGENT, it.state, stateSource = AgentStateSource.HERDR_APP, herdrAppTerminal = it.address))
            }
        }
    }

    private fun withHerdrAppTerminal(agent: RunningAgent, terminal: HerdrAppTerminal): RunningAgent {
        val located = agent.copy(herdrAppTerminal = terminal.address)
        if (urgencyOf(agent.state) > urgencyOf(terminal.state)) return located
        return located.copy(state = terminal.state, stateSource = AgentStateSource.HERDR_APP, details = agent.details.copy(stateSince = null))
    }

    private fun withOrcaState(agent: RunningAgent, orcaAgent: OrcaAgent, workspace: OrcaWorkspace): RunningAgent {
        val pane = orcaAgent.paneKey?.let { OrcaPane(workspace, it) }
        val detailed = agent.copy(activity = orcaAgent.activity, details = agent.details.copy(orcaPane = pane))
        val state = orcaAgent.state ?: return detailed
        if (agent.stateSource == AgentStateSource.HERDR && urgencyOf(agent.state) >= urgencyOf(state)) return detailed
        return detailed.copy(state = state, stateSource = AgentStateSource.ORCA, details = detailed.details.copy(stateSince = orcaAgent.stateStartedAt))
    }

    private fun attributedWorktree(cwd: String, worktrees: List<Worktree>, exact: Set<String>): Worktree? {
        val worktree = owningWorktree(cwd, worktrees) ?: return null
        val root = normalizePath(worktree.path)
        if (root in exact) return worktree.takeIf { normalizePath(cwd) == root }
        var directory = normalizePath(cwd)
        while (directory.length > root.length) {
            if (hasGitEntry(directory)) return null
            directory = directory.substringBeforeLast('/')
        }
        return worktree
    }

    private fun agentName(agentCommand: String): String? =
        agentCommand.trim().substringBefore(' ').substringAfterLast('/').ifEmpty { null }

    private suspend fun run(vararg command: String): String {
        val result = executor.executeWithin(command.toList(), CommandTimeouts.LISTING)
        if (!result.isSuccess) {
            throw WorktreeError.ProcessListingFailed(result.command, result.exitCode)
        }
        return result.stdout
    }

    private companion object {
        const val CLAUDE = "claude"
        const val APP_AGENT = "agent"
        const val LSOF_SOME_NOT_FOUND = 1
        const val TRANSCRIPT_GRACE_MILLIS = 1_000L
        private val TURN_ENDED = setOf(AgentState.DONE, AgentState.IDLE)
        const val UNKNOWN_PID_MAX_AGE_MILLIS = 12 * 60 * 60 * 1_000L
        private val KNOWN_AGENTS = setOf("claude", "codex", "gemini", "cursor-agent", "opencode", "aider", "copilot")
        const val HERDR_TIMEOUT_MILLIS = 5_000L
        const val HERDR_BACK_OFF_MILLIS = 30_000L
    }
}

data class AgentSearch(val agentCommands: List<String>, val worktrees: List<Worktree>, val exact: Boolean = false) {
    companion object {
        fun multirepoFolder(folder: String, agentCommand: String) =
            AgentSearch(listOf(agentCommand), listOf(Worktree(path = folder, branch = null)), exact = true)
    }
}

internal fun fileModifiedAt(path: String): Long? = File(path).lastModified().takeIf { it > 0 }

fun owningWorktree(cwd: String, worktrees: List<Worktree>): Worktree? {
    val path = normalizePath(cwd)
    return worktrees
        .filter { isInside(path, normalizePath(it.path)) }
        .maxByOrNull { normalizePath(it.path).length }
}

internal fun parsePsExecutables(output: String): List<Pair<String, String>> =
    output.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .mapNotNull { line ->
            val pid = line.substringBefore(' ')
            val executable = line.substringAfter(' ', "").trim()
            if (executable.isEmpty()) null else pid to executable
        }
        .toList()
