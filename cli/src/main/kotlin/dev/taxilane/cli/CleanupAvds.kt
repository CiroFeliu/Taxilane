package dev.taxilane.cli

import dev.taxilane.domain.model.AvdProblem
import dev.taxilane.domain.model.EmulatorState
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.usecase.AvdDeletion
import dev.taxilane.domain.usecase.RunningOrphans
import dev.taxilane.engine.TaxilaneEngine

internal const val PRUNE_AVDS = "--prune-avds"

data class AvdPlan(
    val copies: List<String> = emptyList(),
    val orphans: List<String> = emptyList(),
    val emulators: List<String> = emptyList(),
)

internal data class OrphanedAvdPlan(val names: List<String> = emptyList(), val emulators: List<String> = emptyList())

internal class CleanupAvds(private val engine: TaxilaneEngine, private val warn: (String) -> Unit) {

    suspend fun orphans(config: ProjectConfig, deleting: Boolean): OrphanedAvdPlan {
        val orphans = engine.deleteOrphanedAvds.orphans(config)
            .onFailure { warn("taxilane: couldn't look for orphaned AVDs: ${it.message}") }
            .getOrDefault(emptyList())
        if (deleting) return OrphanedAvdPlan(orphans.map { it.name })
        val running = engine.deleteOrphanedAvds.running(config, orphans)
            .onFailure { warn("taxilane: couldn't tell which emulators run the orphaned AVDs: ${it.message}") }
            .getOrDefault(RunningOrphans())
        running.inUse.forEach { (serial, avd) -> warn("taxilane: ${AvdProblem.StillInUse(avd, serial).message}") }
        return OrphanedAvdPlan(orphans.map { it.name } - running.inUse.values.toSet(), running.abandoned.keys.toList())
    }

    suspend fun plan(config: ProjectConfig, candidates: List<Worktree>, orphans: OrphanedAvdPlan, stopEmulators: Boolean): AvdPlan {
        val copies = candidates.associateWith { copiesOf(config, it) }
        val stopping = if (stopEmulators) candidates else candidates.filter { copies.getValue(it).isNotEmpty() }
        val running = if (stopping.isEmpty()) emptyList() else runningEmulators(config, stopping).values
        return AvdPlan(copies.values.flatten(), orphans.names, (running + orphans.emulators).distinct())
    }

    suspend fun runningEmulators(config: ProjectConfig, worktrees: List<Worktree>): Map<String, String> =
        engine.readEmulatorStates(config, worktrees)
            .onFailure { warn("taxilane: couldn't read emulators: ${it.message}") }
            .getOrDefault(emptyMap())
            .filterValues { it.state != EmulatorState.STOPPED }
            .mapValues { it.value.serial }

    fun report(avds: AvdDeletion, say: (String) -> Unit) {
        avds.stoppedEmulators.forEach { say("stopped emulator $it to delete its AVD") }
        avds.deleted.forEach { say("deleted AVD $it") }
        avds.failures.forEach { warn("taxilane: ${it.message}") }
    }

    private fun copiesOf(config: ProjectConfig, worktree: Worktree): List<String> =
        runCatching { engine.removeWorktreeAvds.avdsOf(config, worktree.path) }
            .onFailure { warn("taxilane: couldn't look for the AVDs of ${worktree.path}: ${it.message}") }
            .getOrDefault(emptyList())
}

internal fun avdPlanLines(plan: AvdPlan): List<String> =
    plan.emulators.map { "would stop emulator $it" } +
        plan.copies.map { "would delete AVD $it" } +
        plan.orphans.map { "would delete orphaned AVD $it" }
