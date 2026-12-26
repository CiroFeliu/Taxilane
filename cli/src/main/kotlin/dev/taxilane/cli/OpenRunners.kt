package dev.taxilane.cli

import dev.taxilane.domain.io.AgentRunner
import dev.taxilane.domain.io.ToolPreferenceRepository
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.runnerInUse
import dev.taxilane.engine.AgentRunnerFactory

internal class OpenRunners(
    private val toolPreferences: ToolPreferenceRepository,
    private val factory: AgentRunnerFactory,
) {
    fun inUse(): RunnerId =
        runnerInUse(runCatching { toolPreferences.loadRunner() }.getOrNull()) { factory.create(it, takesFocus = true).isInstalled() }

    fun forCommand(command: CliCommand.Open): AgentRunner = factory.create(command.runner ?: inUse(), takesFocus = !command.noFocus)
}
