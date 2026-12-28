package dev.taxilane.cli

import dev.taxilane.domain.model.BuildTurnState
import dev.taxilane.domain.model.DesktopTurnState
import dev.taxilane.domain.model.MainBranch
import dev.taxilane.domain.model.PhysicalDevicesState
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeStatus
import dev.taxilane.domain.model.printable
import dev.taxilane.domain.model.runSuspendCatching
import dev.taxilane.domain.usecase.AgentDetection
import dev.taxilane.domain.usecase.AgentSearch
import dev.taxilane.domain.usecase.GroupWorktreeState
import dev.taxilane.domain.usecase.HerdrAppFolder
import dev.taxilane.domain.usecase.classifyOrigin
import dev.taxilane.domain.usecase.orLast
import dev.taxilane.engine.TaxilaneEngine
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal data class RepositoryStatus(
    val repository: String,
    val mainBranch: String?,
    val entries: List<WorktreeEntry>,
    val agentsProblem: String? = null,
)

internal data class GitRead(
    val worktrees: List<Worktree>,
    val mainBranch: MainBranch?,
    val statuses: List<Result<WorktreeStatus>?>,
    val bases: Map<String, String>,
    val isComplete: Boolean,
)

internal data class MachineReads(
    val desktop: DesktopTurnState,
    val builds: BuildTurnState,
    val devices: PhysicalDevicesState?,
    val herdrWorktreesRoot: String,
    val herdrApp: HerdrAppFolder?,
)

internal class RepositoryStatusReader(
    private val engine: TaxilaneEngine,
    private val configFor: suspend (String) -> ProjectConfig,
    private val runnerInUse: () -> RunnerId,
) {
    private val ports = engine.ports
    private val orcaReader = engine.orcaReader

    suspend fun read(directory: String): RepositoryStatus {
        val config = configFor(directory)
        return coroutineScope { read(config, async { readMachine(listOf(directory, config.baseRepositoryPath)) }, Semaphore(MAX_CONCURRENT_STATUS_READS)) }
    }

    suspend fun readMachine(repositories: List<String>): MachineReads = coroutineScope {
        val desktopRead = async { engine.readDesktopTurn().getOrElse { DesktopTurnState(holder = null, waiting = emptyList()) } }
        val buildsRead = async { engine.readBuildTurn().getOrElse { BuildTurnState.EMPTY } }
        val devicesRead = async { engine.readPhysicalDevices.ifAnyHeld(repositories) }
        val herdrApp = ports.herdrAppConfig.worktreesRoot()?.takeIf { ports.herdrApp.isInstalled() }?.let { HerdrAppFolder(it, inUse = runnerInUse() == RunnerId.HERDR_APP) }
        MachineReads(desktopRead.await(), buildsRead.await(), devicesRead.await(), ports.herdrConfig.worktreesRoot(), herdrApp)
    }

    suspend fun read(config: ProjectConfig, machineRead: Deferred<MachineReads>, permits: Semaphore): RepositoryStatus {
        val worktrees = engine.project(config).listWorktrees().getOrThrow()
        return coroutineScope {
            val agentsRead = async { detectAgents(listOf(config to worktrees), AgentDetection.NONE) }
            val git = readGit(config, worktrees, permits)
            assembleOnce(config, git, agentsRead.await(), machineRead.await())
        }
    }

    suspend fun readAll(configs: List<ProjectConfig>, machineRead: Deferred<MachineReads>, permits: Semaphore): List<Result<RepositoryStatus>> = coroutineScope {
        val listed = configs.map { config -> async { permits.withPermit { listWorktrees(config) } } }.awaitAll()
        val readable = configs.zip(listed).mapNotNull { (config, worktrees) -> worktrees.getOrNull()?.let { config to it } }
        val agentsRead = async { detectAgents(readable, AgentDetection.NONE) }
        val gitReads = configs.zip(listed).map { (config, worktrees) ->
            async { worktrees.fold({ runSuspendCatching { readGit(config, it, permits) } }, { Result.failure(it) }) }
        }.awaitAll()
        val detection = agentsRead.await()
        val machine = machineRead.await()
        configs.zip(gitReads).map { (config, git) -> git.map { assembleOnce(config, it, detection, machine) } }
    }

    private suspend fun assembleOnce(config: ProjectConfig, git: GitRead, detection: AgentDetection, machine: MachineReads): RepositoryStatus =
        assemble(config, git, detection.agents, machine).copy(agentsProblem = agentsProblem(detection))

    suspend fun listWorktrees(config: ProjectConfig): Result<List<Worktree>> = runSuspendCatching {
        val repository = config.baseRepositoryPath
        require(ports.fileManager.isDirectory(repository)) { "no folder at $repository" }
        engine.project(config).listWorktrees().getOrThrow()
    }

    suspend fun readGit(config: ProjectConfig, worktrees: List<Worktree>, permits: Semaphore): GitRead {
        val project = engine.project(config)
        return coroutineScope {
            val mainBranchRead = async { permits.withPermit { project.resolveMainBranch() } }
            val basesRead = async { permits.withPermit { project.readBaseBranches() } }
            val bases = basesRead.await()
            val resolvedBasesResult = permits.withPermit { project.resolveRecordedBases.resolve(bases.getOrElse { emptyMap() }) }
            val resolvedBases = resolvedBasesResult.getOrElse { emptyMap() }
            val mainBranchResult = mainBranchRead.await()
            val mainBranch = mainBranchResult.getOrNull()
            val reads = worktrees.map { worktree ->
                async {
                    if (worktree.isPrunable) null else permits.withPermit { engine.readWorktreeStatus(worktree, mainBranch, worktree.branch?.let(resolvedBases::get) ?: mainBranch) }
                }
            }.awaitAll()
            val isComplete = mainBranchResult.isSuccess && bases.isSuccess && resolvedBasesResult.isSuccess && reads.none { it?.isFailure == true }
            GitRead(worktrees, mainBranch, reads, bases.getOrElse { emptyMap() }, isComplete)
        }
    }

    suspend fun detectAgents(repositories: List<Pair<ProjectConfig, List<Worktree>>>, last: AgentDetection): AgentDetection {
        val searches = repositories.map { (config, worktrees) -> AgentSearch(config.agents.map { it.agentCommand }, worktrees.filterNot { it.isPrunable }) }
        return engine.detectRunningAgents.detect(searches, last).orLast(last)
    }

    suspend fun assemble(config: ProjectConfig, git: GitRead, agents: Map<String, List<RunningAgent>>, machine: MachineReads): RepositoryStatus {
        val pools = engine.readCustomPools(config.baseRepositoryPath).getOrElse { emptyList() }
        val listeningPorts = orcaReader.ports(git.worktrees)
        val entries = git.worktrees.zip(git.statuses) { worktree, read ->
            WorktreeEntry(
                worktree,
                read?.getOrNull(),
                classifyOrigin(worktree, config, machine.herdrWorktreesRoot, orcaReader.origins(), machine.herdrApp),
                read?.exceptionOrNull()?.let(::failureReason),
                agents[worktree.path].orEmpty(),
                machine.desktop,
                worktree.branch?.let(git.bases::get),
                listeningPorts?.get(worktree.path),
                machine.devices,
                pools,
                machine.builds,
            )
        }
        return RepositoryStatus(config.baseRepositoryPath, git.mainBranch?.name, entries)
    }

    companion object {
        const val MAX_CONCURRENT_STATUS_READS = 8
    }
}

internal fun statusLine(entry: WorktreeEntry): String {
    val (worktree, status, origin) = entry
    val details = buildList {
        add(worktree.branch ?: "(detached)")
        if (worktree.isMain) add("main")
        origin?.let { add("origin=${it.label}") }
        entry.base?.let { add("base=$it") }
        if (worktree.isLocked) add("locked")
        entry.agents.takeIf { it.isNotEmpty() }?.let { agents -> add("agents=${agents.joinToString(",") { agentLabel(it) }}") }
        entry.listeningPorts?.takeIf { it.isNotEmpty() }?.let { ports -> add("listening=${ports.joinToString(",") { it.port.toString() }}") }
        desktopTurnStatusNote(entry.desktop, worktree.path)?.let(::add)
        buildStatusNote(entry.builds, worktree.path)?.let(::add)
        addAll(deviceStatusNotes(entry.devices, worktree.path))
        addAll(customPoolStatusNotes(entry.pools, worktree.path))
        when {
            worktree.isPrunable -> add("folder-missing")
            status == null -> add(statusUnavailable(entry.statusProblem))
            else -> addAll(statusDetails(status))
        }
    }
    return (listOf(worktree.path) + details).joinToString("  ")
}

private fun statusDetails(status: WorktreeStatus): List<String> = buildList {
    add("changes=${status.uncommittedChanges}")
    status.upstream?.let { add("ahead=${it.ahead} behind=${it.behind}") }
    status.base?.let { add("base-ahead=${it.ahead} base-behind=${it.behind} of ${status.baseName}") }
    if (status.isMerged) add("merged")
    if (status.isNotStarted) add("not-started")
}

internal fun groupWorktreeLine(state: GroupWorktreeState, showBranch: Boolean): String {
    val worktree = state.member.worktree
    val details = buildList {
        add(state.member.alias)
        add(printable(worktree.path))
        if (showBranch) add(printable(worktree.branch ?: "(detached)"))
        state.agents.takeIf { it.isNotEmpty() }?.let { agents -> add("agents=${agents.joinToString(",") { agentLabel(it) }}") }
        val read = state.status
        if (read == null) {
            add("folder-missing")
        } else {
            read.fold(
                onSuccess = { status ->
                    add("changes=${status.uncommittedChanges}")
                    status.base?.let { add("ahead=${it.ahead} behind=${it.behind} of ${status.baseName}") }
                    if (status.isMerged) add("merged")
                    if (status.isNotStarted) add("not-started")
                },
                onFailure = { add(statusUnavailable(failureReason(it))) },
            )
        }
    }
    return details.joinToString("  ")
}

private fun statusUnavailable(problem: String?): String = "status-unavailable ($problem)"

internal fun agentLabel(agent: RunningAgent): String {
    val details = listOfNotNull(agent.state?.let { it.name.lowercase() }) + agent.sessions.map { it.name }
    return if (details.isEmpty()) agent.name else "${agent.name}(${details.joinToString(", ")})"
}
