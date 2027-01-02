package dev.taxilane.domain.model

import java.time.Instant

internal fun deviceUnavailableSummary(request: DeviceRequest, blocks: List<DeviceBlock>, waiting: Int): String {
    val reasons = blocks.map { block ->
        when (block) {
            is DeviceBlock.Held -> "${block.device.device.displayName} is held by ${block.device.holderName}" + block.device.holdNote()
            is DeviceBlock.Disconnected -> "${block.device.displayName} isn't connected (last seen ${Instant.ofEpochMilli(block.device.lastSeen).toLastSeenText()}); connect it"
            is DeviceBlock.Withdrawn -> "${block.device.displayName} isn't lent to agents"
            is DeviceBlock.Unusable -> "${block.device.displayName} can't be used yet: ${block.usability.note}"
            is DeviceBlock.Unread -> "${block.device.displayName}'s connection couldn't be read: ${block.problem.note}"
        }
    }
    val queue = when (waiting) {
        0 -> emptyList()
        1 -> listOf("1 worktree is waiting for one")
        else -> listOf("$waiting worktrees are waiting for one")
    }
    val all = reasons + queue
    return "Couldn't acquire ${request.describe()}" + if (all.isEmpty()) "" else ": " + all.joinToString("; ")
}

internal fun deviceUnavailableAdvice(blocks: List<DeviceBlock>): String {
    val unread = blocks.filterIsInstance<DeviceBlock.Unread>()
    return when {
        unread.isEmpty() || unread.size < blocks.size -> ". Wait for one with --wait"
        unread.any { it.problem == DeviceReadProblem.SDK_NOT_FOUND } -> ". Set ANDROID_HOME, or sdk.dir in the repository's local.properties"
        else -> ". Check that adb runs"
    }
}

internal fun HeldDevice.holdNote(): String = buildString {
    if (agentState == AgentState.WORKING) append(", agent working") else append(" until ${expiresAt.toLocalClockTime()}")
    append(connectionNote(", "))
}

fun HeldDevice.connectionNote(prefix: String): String = when {
    connectionProblem != null -> "${prefix}connection unknown: ${connectionProblem.note}"
    isConnected -> ""
    else -> "${prefix}disconnected"
}
