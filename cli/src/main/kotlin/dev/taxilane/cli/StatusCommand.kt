package dev.taxilane.cli

import dev.taxilane.domain.model.BuildTurnState
import dev.taxilane.domain.model.DesktopTurnState
import dev.taxilane.domain.model.PhysicalDevicesState
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.WorktreeStatus
import dev.taxilane.domain.usecase.GroupWorktreeState
import dev.taxilane.domain.usecase.HerdrAppFolder
import dev.taxilane.domain.usecase.classifyOrigin
import dev.taxilane.engine.TaxilaneEngine
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal data class RepositoryStatus(val repository: String, val mainBranch: String?, val entries: List<WorktreeEntry>)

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
        return coroutineScope { read(config, async { readMachine() }, Semaphore(MAX_CONCURRENT_STATUS_READS)) }
    }

    suspend fun readMachine(): MachineReads = coroutineScope {
        val desktopRead = async { engine.readDesktopTurn().getOrElse { DesktopTurnState(holder = null, waiting = emptyList()) } }
        val buildsRead = async { engine.readBuildTurn().getOrElse { BuildTurnState.EMPTY } }
        val devicesRead = async { engine.readPhysicalDevices.ifAnyHeld() }
        val herdrApp = ports.herdrAppConfig.worktreesRoot()?.takeIf { ports.herdrApp.isInstalled() }?.let { HerdrAppFolder(it, inUse = runnerInUse() == RunnerId.HERDR_APP) }
        MachineReads(desktopRead.await(), buildsRead.await(), devicesRead.await(), ports.herdrConfig.worktreesRoot(), herdrApp)
    }

    suspend fun read(config: ProjectConfig, machineRead: Deferred<MachineReads>, permits: Semaphore): RepositoryStatus {
        val project = engine.project(config)
        val worktrees = project.listWorktrees().getOrThrow()
        return coroutineScope {
            val mainBranchRead = async { project.resolveMainBranch().getOrNull() }
            val agentsRead = async { engine.detectRunningAgents(config, worktrees.filterNot { it.isPrunable }).getOrNull().orEmpty() }
            val poolsRead = async { engine.readCustomPools(config.baseRepositoryPath).getOrElse { emptyList() } }
            val basesRead = async { project.readBaseBranches().getOrElse { emptyMap() } }
            val resolvedBasesRead = async { project.resolveRecordedBases() }
            val mainBranch = mainBranchRead.await()
            val resolvedBases = resolvedBasesRead.await()
            val reads = worktrees.map { worktree ->
                async {
                    if (worktree.isPrunable) null else permits.withPermit { engine.readWorktreeStatus(worktree, mainBranch, worktree.branch?.let(resolvedBases::get) ?: mainBranch) }
                }
            }.awaitAll()
            val agents = agentsRead.await()
            val bases = basesRead.await()
            val pools = poolsRead.await()
            val listeningPorts = orcaReader.ports(worktrees)
            val machine = machineRead.await()
            val entries = worktrees.zip(reads) { worktree, read ->
                WorktreeEntry(
                    worktree,
                    read?.getOrNull(),
                    classifyOrigin(worktree, config, machine.herdrWorktreesRoot, orcaReader.origins(), machine.herdrApp),
                    read?.exceptionOrNull()?.let(::failureReason),
                    agents[worktree.path].orEmpty(),
                    machine.desktop,
                    worktree.branch?.let(bases::get),
                    listeningPorts?.get(worktree.path),
                    machine.devices,
                    pools,
                    machine.builds,
                )
            }
            RepositoryStatus(config.baseRepositoryPath, mainBranch?.name, entries)
        }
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
        add(worktree.path)
        if (showBranch) add(worktree.branch ?: "(detached)")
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
