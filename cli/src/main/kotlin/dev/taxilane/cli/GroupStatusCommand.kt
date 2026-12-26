package dev.taxilane.cli

import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.runSuspendCatching
import dev.taxilane.domain.usecase.MultirepoMember
import dev.taxilane.domain.usecase.MultirepoState
import dev.taxilane.domain.usecase.ReadGroupsUseCase
import dev.taxilane.domain.usecase.RepositoryBases
import dev.taxilane.engine.TaxilaneEngine
import kotlinx.coroutines.delay
import kotlin.time.TimeSource

internal fun groupsReader(engine: TaxilaneEngine) = ReadGroupsUseCase(
    engine.detectGroups,
    resolveBases = { member ->
        val project = engine.project(member.config)
        val main = project.resolveMainBranch()
        val recorded = project.readBaseBranches()
        val resolved = runSuspendCatching { project.resolveRecordedBases.resolve(recorded.getOrElse { emptyMap() }) }
        RepositoryBases(main.getOrNull(), resolved.getOrElse { emptyMap() }, listOf(main, recorded, resolved).all { it.isSuccess })
    },
    readStatus = { member, mainBranch, base -> engine.readWorktreeStatus(member.worktree, mainBranch, base) },
    detectAgents = engine.detectRunningAgents::detect,
)

internal class GroupStatusCommand(
    private val readGroups: ReadGroupsUseCase,
    private val fileManager: FileManager,
    private val out: Appendable,
    private val err: Appendable,
) {
    suspend fun run(command: CliCommand.Status, multirepo: Multirepo, members: List<MultirepoMember>): Int = when {
        command.watch -> GroupsWatchCommand(readGroups, fileManager, WatchOutput(out, ::delay), TimeSource.Monotonic).run(multirepo, members, command.intervalSeconds)
        else -> printOnce(multirepo, readGroups(members), command.json)
    }

    private fun printOnce(multirepo: Multirepo, state: MultirepoState, json: Boolean): Int {
        val problem = agentsProblem(state.detection)
        if (json) out.append(groupStatusJson(multirepo, state, problem).compact()).append('\n') else printLines(state)
        noteUncheckedAgents(err, problem)
        return TaxilaneCli.EXIT_OK
    }

    private fun printLines(state: MultirepoState) {
        state.worktrees.failures.forEach { (alias, error) -> err.append("taxilane: couldn't list the worktrees of $alias: ${failureReason(error)}\n") }
        if (state.groups.isEmpty()) out.append("No groups.\n")
        state.groups.forEach { group ->
            out.append(group.group.branch).append('\n')
            group.worktrees.forEach { out.append("  ${groupWorktreeLine(it, showBranch = false)}\n") }
        }
        if (state.ungrouped.isNotEmpty()) {
            out.append("ungrouped\n")
            state.ungrouped.forEach { out.append("  ${groupWorktreeLine(it, showBranch = true)}\n") }
        }
    }
}
