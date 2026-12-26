package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.AgentSessionDetails
import dev.taxilane.domain.model.RunningAgent

internal fun Map<String, List<RunningAgent>>.withoutPids(): Map<String, List<RunningAgent>> =
    mapValues { (_, agents) -> agents.map { it.copy(pid = null, details = AgentSessionDetails()) } }
