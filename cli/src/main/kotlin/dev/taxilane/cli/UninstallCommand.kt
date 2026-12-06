package dev.taxilane.cli

import dev.taxilane.domain.usecase.MachineUninstall
import dev.taxilane.domain.usecase.UninstallOutcome
import dev.taxilane.domain.usecase.UninstallPreview

data class UninstallCommand(val yes: Boolean = false, val json: Boolean = false) : CliCommand

internal fun parseUninstall(rest: List<String>): UninstallCommand {
    var command = UninstallCommand()
    rest.forEach { argument ->
        command = when (argument) {
            "--yes", "-y" -> command.copy(yes = true)
            "--json" -> command.copy(json = true)
            else -> throw usageError(argument)
        }
    }
    return command
}

private fun usageError(argument: String): UsageException =
    if (argument.startsWith("-")) UsageException("unknown option '$argument' for 'uninstall'") else UsageException("'uninstall' takes no arguments, got '$argument'")

internal class UninstallCommands(
    private val uninstall: () -> MachineUninstall,
    private val appIsOpen: () -> Boolean,
    private val out: (String) -> Unit,
    private val err: (String) -> Unit,
    private val confirm: (String) -> Boolean,
) {

    suspend fun run(command: UninstallCommand): Int {
        if (appIsOpen()) {
            err(UNINSTALL_APP_OPEN)
            return EXIT_FAILURE
        }
        val machine = uninstall()
        val preview = machine.preview()
        if (command.json) return json(command, machine, preview)
        if (preview.isEmpty) {
            out(UNINSTALL_NOTHING_LEFT)
            uninstallNotes(preview).forEach(out)
            return EXIT_OK
        }
        uninstallPreviewLines(preview).forEach(out)
        uninstallNotes(preview).forEach(out)
        if (!command.yes && !confirm(UNINSTALL_QUESTION)) {
            out(UNINSTALL_NOTHING_REMOVED)
            return EXIT_OK
        }
        val outcomes = machine.apply(preview.items)
        outcomes.forEach { outcome -> uninstallOutcomeLine(outcome).let { if (outcome.removed) out(it) else err(it) } }
        return exitCode(outcomes)
    }

    private suspend fun json(command: UninstallCommand, machine: MachineUninstall, preview: UninstallPreview): Int {
        val outcomes = if (command.yes) machine.apply(preview.items) else null
        out(uninstallJson(preview, outcomes).compact())
        return exitCode(outcomes.orEmpty())
    }

    private fun exitCode(outcomes: List<UninstallOutcome>): Int = if (outcomes.all { it.removed }) EXIT_OK else EXIT_FAILURE

    private companion object {
        const val EXIT_OK = 0
        const val EXIT_FAILURE = 1
    }
}
