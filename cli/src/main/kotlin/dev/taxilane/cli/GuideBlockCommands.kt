package dev.taxilane.cli

import dev.taxilane.domain.model.AgentFile
import dev.taxilane.domain.model.GuideAgentPaths
import dev.taxilane.domain.model.RepositoryFile
import dev.taxilane.domain.model.UserFile
import dev.taxilane.domain.model.printable
import dev.taxilane.domain.model.runSuspendCatching
import dev.taxilane.domain.usecase.AgentInstructionsBlock
import dev.taxilane.domain.usecase.GuideBlockState
import dev.taxilane.domain.usecase.GuideBlockStatus
import kotlinx.serialization.json.JsonObject
import java.nio.file.Path

internal class GuideConsole(val out: (String) -> Unit, val err: (String) -> Unit, val confirm: (String) -> Boolean)

internal class GuideBlockCommands(
    private val block: AgentInstructionsBlock,
    private val workingDirectory: String,
    private val agentPath: (String) -> String,
    private val worktreeTopLevel: suspend (String) -> String,
    private val sessionStartHookInstalled: suspend () -> Boolean,
    private val console: GuideConsole,
) {

    suspend fun run(command: CliCommand.GuideBlock): Int {
        if (command.action == GuideAction.STATUS) return status(command)
        val file = target(command)
        val install = command.action == GuideAction.INSTALL
        val current = block.status(file.path)
        val warnings = duplicateWarnings(listOf(current)).takeIf { install }.orEmpty()
        val upToDate = if (install) current.state == GuideBlockState.INSTALLED else !current.hasBlock
        if (upToDate) reportUpToDate(command, current, warnings) else change(command, file, current, warnings)
        return EXIT_OK
    }

    private fun reportUpToDate(command: CliCommand.GuideBlock, current: GuideBlockStatus, warnings: List<String>) {
        if (command.json) return printJson(guideResultJson(current, applied = false, warnings = warnings))
        val install = command.action == GuideAction.INSTALL
        console.out(if (install) "The Taxilane guide block is already installed in ${current.path}" else "There is no Taxilane guide block in ${current.path}")
        printWarnings(warnings)
    }

    private fun change(command: CliCommand.GuideBlock, file: AgentFile, current: GuideBlockStatus, warnings: List<String>) {
        val install = command.action == GuideAction.INSTALL
        val shown = withLinkTarget(file.path, block.prepareChange(file).getOrThrow())
        if (!command.json) {
            console.out(if (install) "Will write this block to $shown:" else "Will remove the Taxilane guide block from $shown")
            if (install) console.out(AgentInstructionsBlock.current())
        }
        val confirmed = command.yes || (!command.json && console.confirm(if (install) "Write it? [y/N] " else "Remove it? [y/N] "))
        val result = if (confirmed) (if (install) block.install(file) else block.uninstall(file)).getOrThrow() else current
        when {
            command.json -> printJson(guideResultJson(result, applied = confirmed, warnings = warnings))
            confirmed -> {
                console.out(if (install) "Installed in ${file.path}" else "Removed from ${file.path}")
                printWarnings(warnings)
            }
            else -> console.out("Nothing written.")
        }
    }

    private suspend fun target(command: CliCommand.GuideBlock): AgentFile = when {
        command.agent != null -> UserFile(agentPath(command.agent))
        command.file != null -> block.fileAt(givenPath(command.file))
        else -> projectInstructions()
    }

    private fun givenPath(path: String): String {
        val absolute = absolutePath(path, workingDirectory)
        return if (".." in absolute.split('/', '\\')) Path.of(absolute).normalize().toString().replace('\\', '/') else absolute
    }

    private suspend fun projectInstructions(): RepositoryFile {
        val worktree = worktreeTopLevel(workingDirectory)
        return RepositoryFile("${worktree.trimEnd('/')}/AGENTS.md", worktree)
    }

    private suspend fun status(command: CliCommand.GuideBlock): Int {
        val targets = buildList {
            GuideAgentPaths.agents.forEach { add(it to agentPath(it)) }
            runSuspendCatching { projectInstructions() }.getOrNull()?.let { add("project" to it.path) }
            command.file?.let { add("file" to givenPath(it)) }
        }
        val statuses = targets.map { (label, path) -> label to block.status(path) }
        val warnings = duplicateWarnings(statuses.map { it.second }) + hookAndBlockWarnings(statuses)
        if (command.json) {
            printJson(guideStatusJson(statuses, warnings))
            return EXIT_OK
        }
        statuses.forEach { (label, status) -> console.out("$label: ${status.state.name.lowercase()}  ${status.path}") }
        printWarnings(warnings)
        return EXIT_OK
    }

    private fun duplicateWarnings(statuses: List<GuideBlockStatus>): List<String> =
        statuses.filter { it.duplicatesOutside }.map {
            "${it.path} mentions 'taxilane new', 'taxilane open' or 'taxilane clean' outside the block, so it may repeat the guide; " +
                "run 'taxilane guide --migrate --file ${it.path}' to review it"
        }

    private suspend fun hookAndBlockWarnings(statuses: List<Pair<String, GuideBlockStatus>>): List<String> {
        val readByClaude = statuses.filter { (label, status) -> label in setOf("project", "file") && status.hasBlock }
        if (readByClaude.isEmpty() || !sessionStartHookInstalled()) return emptyList()
        return readByClaude.map { (_, status) ->
            "Claude Code gets the rules twice: its SessionStart hook is installed and ${status.path} also has the block"
        }
    }

    private fun printWarnings(warnings: List<String>) = warnings.forEach { console.err("taxilane: warning: $it") }

    private fun printJson(json: JsonObject) = console.out(json.compact())

    private companion object {
        const val EXIT_OK = 0
    }
}

internal fun withLinkTarget(path: String, linkTarget: String?): String = if (linkTarget == null) path else "$path (a link to ${printable(linkTarget)})"
