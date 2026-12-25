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

    fun forCommand(command: CliCommand.Open): AgentRunner = factory.create(idFor(command), takesFocus = !command.noFocus)

    fun focusRefusal(command: CliCommand.Open): String? {
        if (!command.noFocus) return null
        val runner = idFor(command)
        return if (runner == RunnerId.HERDR) null else "taxilane: --no-focus only works with Herdr, and this would open in ${runner.displayName}"
    }

    private fun idFor(command: CliCommand.Open): RunnerId = command.runner ?: inUse()
}
