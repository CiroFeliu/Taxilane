package dev.taxilane

import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.ObservedPort
import dev.taxilane.domain.model.OrcaOpening
import dev.taxilane.domain.model.OrcaPane
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.usecase.OrcaOrigins

data class OrcaUseCases(
    val open: suspend (Worktree, AgentLaunchConfig) -> Result<OrcaOpening>,
    val withTerminals: suspend (List<String>) -> Set<String> = { emptySet() },
    val origins: () -> OrcaOrigins? = { null },
    val ports: (List<Worktree>) -> Map<String, List<ObservedPort>>? = { null },
    val focus: suspend (OrcaPane) -> Result<Unit> = { Result.failure(WorktreeError.OrcaNotInstalled) },
) {
    companion object {
        val NONE = OrcaUseCases(open = { _, _ -> Result.failure(WorktreeError.OrcaNotInstalled) })
    }
}
