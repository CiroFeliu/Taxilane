package dev.taxilane.cli

import dev.taxilane.domain.usecase.AgentDetection

internal fun agentsProblem(detection: AgentDetection): String? = detection.scanFailure?.let(::failureReason)

internal fun noteUncheckedAgents(err: Appendable, problem: String?) {
    if (problem != null) err.append("taxilane: couldn't check for running agents, so the ones shown may not be all: $problem\n")
}
