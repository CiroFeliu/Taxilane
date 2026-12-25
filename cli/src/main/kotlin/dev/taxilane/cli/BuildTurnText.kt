package dev.taxilane.cli

import dev.taxilane.domain.model.BuildSize
import dev.taxilane.domain.model.BuildSlot
import dev.taxilane.domain.model.BuildTurnState
import dev.taxilane.domain.model.BuildWaitProgress
import dev.taxilane.domain.model.UnwrappedBuild
import dev.taxilane.domain.model.WaitTicket
import dev.taxilane.domain.model.buildSize
import dev.taxilane.domain.model.repositoryPath
import dev.taxilane.domain.model.slotsInUse
import dev.taxilane.domain.model.toLocalClockTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant

internal fun buildWaitProgressLine(progress: BuildWaitProgress): String {
    val slots = if (progress.limit == 1) "1 build slot" else "${progress.limit} build slots"
    val inUse = progress.running.slotsInUse
    val holders = progress.running.joinToString(", ") { it.displayName }
    val holding = when {
        progress.running.isEmpty() -> "free for earlier waiters"
        inUse.fills(progress.limit) -> "held by $holders"
        else -> "${inUse.text()} in use by $holders"
    }
    return "waiting for a build slot: ${ordinal(progress.position)} of ${progress.waiting} in line for $slots, $holding"
}

internal fun buildStateLines(state: BuildTurnState): List<String> = buildList {
    val limit = state.limit
    add(
        when (limit) {
            null -> "build slots: no limit, ${state.running.size} running"
            else -> "build slots: ${state.running.slotsInUse.text()} of $limit in use"
        },
    )
    state.running.forEach { add("  ${it.displayName} running `${it.command}` since ${clockTime(it.since)}${sizeMark(it.size)}") }
    state.waiting.forEachIndexed { index, ticket ->
        add("  ${index + 1}. ${ticket.displayName} waiting since ${clockTime(ticket.since)}${sizeMark(ticket.buildSize)}")
    }
}

internal fun buildStateJson(state: BuildTurnState): JsonObject = buildJsonObject {
    put("limit", state.limit)
    put("inUse", Json.parseToJsonElement(state.running.slotsInUse.text()))
    put("running", buildJsonArray { state.running.forEach { add(runningJson(it)) } })
    put("waiting", buildJsonArray { state.waiting.forEach { add(waiterJson(it)) } })
}

internal fun buildStatusNote(state: BuildTurnState, worktreePath: String): String? {
    val running = state.running.count { sameBuildPath(it.worktreePath, worktreePath) }
    val position = state.waiting.indexOfFirst { sameBuildPath(it.worktreePath, worktreePath) }
    return when {
        position >= 0 -> "build(waiting ${position + 1}/${state.waiting.size})"
        running > 0 -> "build(running $running)"
        else -> null
    }
}

internal fun worktreeBuildJson(state: BuildTurnState, worktreePath: String): JsonObject? {
    val running = state.running.count { sameBuildPath(it.worktreePath, worktreePath) }
    val position = state.waiting.indexOfFirst { sameBuildPath(it.worktreePath, worktreePath) }
    if (running == 0 && position < 0) return null
    return buildJsonObject {
        put("running", running)
        put("waiting", (position + 1).takeIf { position >= 0 })
    }
}

internal fun buildTurnDenial(builds: List<UnwrappedBuild>): String =
    "Heavy builds share the machine's build slots. Run it through the build turn instead: " +
        builds.joinToString("; ") { build -> "`" + (build.assignments + "taxilane build run -- ${build.command}").joinToString(" ") + "`" } +
        ", in the background or with a long enough shell timeout, since it can wait up to 30 minutes for a slot."

private fun runningJson(slot: BuildSlot): JsonObject = buildJsonObject {
    put("repository", slot.repositoryPath)
    put("worktree", slot.worktreePath)
    put("command", slot.command)
    put("size", slot.size.key)
    put("since", Instant.ofEpochMilli(slot.since).toString())
}

private fun waiterJson(ticket: WaitTicket): JsonObject = buildJsonObject {
    put("repository", ticket.repositoryPath)
    put("worktree", ticket.worktreePath)
    put("size", ticket.buildSize.key)
    put("since", Instant.ofEpochMilli(ticket.since).toString())
}

private fun sizeMark(size: BuildSize): String = if (size == BuildSize.SMALL) " (small)" else ""

private fun sameBuildPath(first: String, second: String): Boolean =
    first.replace('\\', '/').trimEnd('/') == second.replace('\\', '/').trimEnd('/')

private fun clockTime(epochMillis: Long): String = Instant.ofEpochMilli(epochMillis).toLocalClockTime()
