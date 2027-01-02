package dev.taxilane.infrastructure

import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.HerdrClient
import dev.taxilane.domain.model.HerdrAgent
import dev.taxilane.domain.model.HerdrPane
import dev.taxilane.domain.model.HerdrPaneMetadata
import dev.taxilane.domain.model.HerdrPaneProcesses
import dev.taxilane.domain.model.HerdrPlugin
import dev.taxilane.domain.model.HerdrPluginStep
import dev.taxilane.domain.model.HerdrShellDirectory
import dev.taxilane.domain.model.HerdrTab
import dev.taxilane.domain.model.HerdrWorkspace
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.HerdrWorktreeOpening
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.runSuspendCatching
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.longOrNull

class CliHerdrClient(
    private val executor: ShellCommandExecutor,
    private val findExecutable: (String) -> String?,
    private val osName: String = System.getProperty("os.name", ""),
) : HerdrClient {

    override fun isInstalled(): Boolean = location() != null

    override fun location(): String? = findExecutable(binaryName())

    override suspend fun openWorktree(repository: String, path: String, label: String, focus: Boolean): HerdrWorktreeOpening {
        val arguments = listOf("worktree", "open", "--cwd", repository, "--path", path, "--label", label, focusFlag(focus))
        val result = run(arguments)
        val workspaceId = (result.field("workspace") as? JsonObject)?.string("workspace_id")
        val rootPaneId = (result.field("root_pane") as? JsonObject)?.string("pane_id")
        if (workspaceId == null || rootPaneId == null) throw unexpectedResponse(arguments)
        val alreadyOpen = (result.field("already_open") as? JsonPrimitive)?.booleanOrNull ?: false
        return HerdrWorktreeOpening(workspaceId = workspaceId, rootPaneId = rootPaneId, alreadyOpen = alreadyOpen)
    }

    override suspend fun splitPane(paneId: String, cwd: String, environment: List<Pair<String, String>>, focus: Boolean): String {
        val arguments = listOf("pane", "split", paneId, "--direction", "right", "--cwd", cwd) +
            environment.flatMap { (name, value) -> listOf("--env", "$name=$value") } +
            focusFlag(focus)
        return (run(arguments).field("pane") as? JsonObject)?.string("pane_id") ?: throw unexpectedResponse(arguments)
    }

    override suspend fun createTab(workspaceId: String, cwd: String, environment: List<Pair<String, String>>, focus: Boolean): String {
        val arguments = listOf("tab", "create", "--workspace", workspaceId, "--cwd", cwd) +
            environment.flatMap { (name, value) -> listOf("--env", "$name=$value") } +
            focusFlag(focus)
        return (run(arguments).field("root_pane") as? JsonObject)?.string("pane_id") ?: throw unexpectedResponse(arguments)
    }

    override suspend fun closePane(paneId: String) {
        run(listOf("pane", "close", paneId))
    }

    override suspend fun runInPane(paneId: String, command: String) {
        run(listOf("pane", "run", paneId, command))
    }

    override suspend fun openWorktreeWorkspaces(repository: String): Map<String, String> {
        val arguments = listOf("worktree", "list", "--cwd", repository)
        val worktrees = run(arguments).field("worktrees") as? JsonArray ?: throw unexpectedResponse(arguments)
        return worktrees.filterIsInstance<JsonObject>().mapNotNull { worktree ->
            val path = worktree.string("path")
            val workspaceId = worktree.string("open_workspace_id")
            if (path != null && workspaceId != null) path to workspaceId else null
        }.toMap()
    }

    override suspend fun closeWorkspace(workspaceId: String) {
        run(listOf("workspace", "close", workspaceId))
    }

    override suspend fun listAgents(): List<HerdrAgent> {
        val arguments = listOf("agent", "list")
        val agents = run(arguments).field("agents") as? JsonArray ?: throw unexpectedResponse(arguments)
        return agents.filterIsInstance<JsonObject>().mapNotNull { agent ->
            val name = agent.string("agent")
            val directory = agent.string("foreground_cwd") ?: agent.string("cwd")
            val paneId = agent.string("pane_id")
            if (name != null && directory != null && paneId != null) {
                HerdrAgent(
                    name,
                    agentState(agent.string("agent_status")),
                    directory,
                    paneId,
                    agent.flag("focused"),
                    agent.string("display_agent"),
                    sessionId(agent),
                    agent.string("tab_id"),
                    agent.string("terminal_title_stripped").orEmpty().trim().ifEmpty { null },
                )
            } else {
                null
            }
        }
    }

    override suspend fun listTabs(): List<HerdrTab> {
        val arguments = listOf("tab", "list")
        val tabs = run(arguments).field("tabs") as? JsonArray ?: throw unexpectedResponse(arguments)
        return tabs.filterIsInstance<JsonObject>().mapNotNull { tab ->
            val id = tab.string("tab_id") ?: return@mapNotNull null
            HerdrTab(id, tab.string("label").orEmpty().trim())
        }
    }

    override suspend fun focusAgent(paneId: String) {
        run(listOf("agent", "focus", paneId))
    }

    override suspend fun createWorkspace(cwd: String, label: String, focus: Boolean): HerdrWorktreeOpening {
        val arguments = listOf("workspace", "create", "--cwd", cwd, "--label", label, focusFlag(focus))
        val result = run(arguments)
        val workspaceId = (result.field("workspace") as? JsonObject)?.string("workspace_id")
        val rootPaneId = (result.field("root_pane") as? JsonObject)?.string("pane_id")
        if (workspaceId == null || rootPaneId == null) throw unexpectedResponse(arguments)
        return HerdrWorktreeOpening(workspaceId = workspaceId, rootPaneId = rootPaneId, alreadyOpen = false)
    }

    override suspend fun listWorkspaces(): List<HerdrWorkspace> {
        val arguments = listOf("workspace", "list")
        val workspaces = run(arguments).field("workspaces") as? JsonArray ?: throw unexpectedResponse(arguments)
        return workspaces.filterIsInstance<JsonObject>().mapNotNull { workspace ->
            val id = workspace.string("workspace_id") ?: return@mapNotNull null
            HerdrWorkspace(id, workspace.string("label").orEmpty(), (workspace["worktree"] as? JsonObject)?.string("checkout_path"))
        }
    }

    override suspend fun listPanes(workspaceId: String?): List<HerdrPane> {
        val arguments = listOf("pane", "list") + listOfNotNull(workspaceId).flatMap { listOf("--workspace", it) }
        val panes = run(arguments).field("panes") as? JsonArray ?: throw unexpectedResponse(arguments)
        return panes.filterIsInstance<JsonObject>().mapNotNull { pane ->
            val paneId = pane.string("pane_id") ?: return@mapNotNull null
            val paneWorkspaceId = pane.string("workspace_id") ?: return@mapNotNull null
            HerdrPane(
                paneId = paneId,
                workspaceId = paneWorkspaceId,
                directory = pane.string("foreground_cwd") ?: pane.string("cwd"),
                agent = pane.string("agent"),
                agentStatus = pane.string("agent_status") ?: HerdrPane.UNKNOWN_AGENT_STATUS,
                focused = pane.flag("focused"),
            )
        }
    }

    override suspend fun focusWorkspace(workspaceId: String) {
        run(listOf("workspace", "focus", workspaceId))
    }

    override suspend fun paneProcesses(paneId: String): HerdrPaneProcesses? {
        val info = try {
            run(listOf("pane", "process-info", "--pane", paneId)).field("process_info") as? JsonObject
        } catch (error: WorktreeError) {
            null
        } ?: return null
        val shellPid = info.long("shell_pid")
        val foregroundProcessGroupId = info.long("foreground_process_group_id")
        if (shellPid == null || foregroundProcessGroupId == null) return null
        val foregroundPids = (info["foreground_processes"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>().mapNotNull { it.long("pid") }.toSet()
        return HerdrPaneProcesses(shellPid, foregroundProcessGroupId, shellDirectory(info, shellPid), foregroundPids)
    }

    override suspend fun readPane(paneId: String): String? {
        val command = command(listOf("pane", "read", paneId, "--source", "recent", "--lines", PANE_READ_LINES, "--format", "text"))
        val result = runSuspendCatching { executor.executeWithin(command, CommandTimeouts.LOCAL_TOOL) }.getOrNull()
        return result?.takeIf { it.isSuccess }?.stdout
    }

    private fun shellDirectory(info: JsonObject, shellPid: Long): HerdrShellDirectory {
        val shell = (info["foreground_processes"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
            .firstOrNull { it.long("pid") == shellPid } ?: return HerdrShellDirectory.Unknown
        return shell.string("cwd")?.let(HerdrShellDirectory::At) ?: HerdrShellDirectory.Lost
    }

    override suspend fun listPlugins(): List<HerdrPlugin> {
        val arguments = listOf("plugin", "list", "--json")
        val plugins = run(arguments).field("plugins") as? JsonArray ?: throw unexpectedResponse(arguments)
        return plugins.filterIsInstance<JsonObject>().mapNotNull(::plugin)
    }

    override suspend fun changePlugins(step: HerdrPluginStep) {
        run(step.arguments)
    }

    override suspend fun reportPaneMetadata(metadata: HerdrPaneMetadata) {
        val labels = metadata.stateLabels.flatMap { (status, label) -> listOf("--state-label", "$status=$label") }
        val shown = metadata.displayAgent
        val name = if (shown == null) listOf("--clear-display-agent") else listOf("--display-agent", shown)
        run(reportMetadata(metadata.paneId, metadata.sequence) + listOf("--agent", metadata.agent) + name + labels)
    }

    override suspend fun clearPaneMetadata(paneId: String, sequence: Long) {
        run(reportMetadata(paneId, sequence) + listOf("--clear-display-agent", "--clear-state-labels"))
    }

    override suspend fun reloadConfig(): Boolean {
        val result = run(listOf("server", "reload-config"))
        return result.field("status") == JsonPrimitive("applied") && result.field("diagnostics") == JsonArray(emptyList())
    }

    private fun focusFlag(focus: Boolean): String = if (focus) "--focus" else "--no-focus"

    private fun reportMetadata(paneId: String, sequence: Long): List<String> =
        listOf("pane", "report-metadata", paneId, "--source", HerdrPaneMetadata.SOURCE, "--seq", sequence.toString())

    private fun plugin(entry: JsonObject): HerdrPlugin? {
        val id = entry.string("plugin_id") ?: return null
        val enabled = (entry["enabled"] as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull ?: return null
        val warnings = (entry["warnings"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.stringOrNull() }
        return HerdrPlugin(id, enabled, (entry["source"] as? JsonObject)?.string("kind"), entry.string("plugin_root"), warnings)
    }

    private fun agentState(status: String?): AgentState? = when (status) {
        "working" -> AgentState.WORKING
        "blocked" -> AgentState.BLOCKED
        "done" -> AgentState.DONE
        "idle" -> AgentState.IDLE
        else -> null
    }

    fun executable(): String = findExecutable(binaryName()) ?: binaryName()

    private fun binaryName(): String = if (osName.startsWith("Windows", ignoreCase = true)) "herdr.exe" else "herdr"

    private fun command(arguments: List<String>): List<String> = listOf(executable()) + arguments

    private fun unexpectedResponse(arguments: List<String>) = failed(command(arguments)) { "unexpected response from Herdr" }

    private fun failed(command: List<String>, detail: (HerdrEnvironmentValues) -> String): WorktreeError.HerdrCommandFailed {
        val values = HerdrEnvironmentValues(command)
        return WorktreeError.HerdrCommandFailed(values.shownCommand, detail(values))
    }

    private suspend fun run(arguments: List<String>): JsonObject? {
        val command = command(arguments)
        val result = try {
            executor.executeWithin(command, CommandTimeouts.LOCAL_TOOL)
        } catch (error: CommandExecutionException.TimedOut) {
            throw failed(command) { CommandExecutionException.TimedOut(it.shownCommand, error.limit).message }
        } catch (error: CommandExecutionException) {
            if (location() == null) throw WorktreeError.HerdrNotInstalled
            throw failed(command) { listOfNotNull("couldn't start it", error.cause.message?.let(it::hide)).joinToString(": ") }
        }
        val response = parse(result.stdout)
        if (!result.isSuccess || response?.get("error") != null) {
            val message = errorMessage(response) ?: errorMessage(parse(result.stderr))
            val explanation = message ?: result.stderr.trim().ifBlank { null }
            throw failed(command) { if (explanation == null) "exit code ${result.exitCode}" else it.hide(explanation) }
        }
        return response?.get("result") as? JsonObject
    }

    private fun parse(stdout: String): JsonObject? =
        stdout.takeIf { it.isNotBlank() }?.let { runSuspendCatching { Json.parseToJsonElement(it) as? JsonObject }.getOrNull() }

    private fun errorMessage(response: JsonObject?): String? =
        (response?.get("error") as? JsonObject)?.string("message")

    private fun JsonObject?.field(name: String): JsonElement? = this?.get(name)

    private fun JsonObject.long(name: String): Long? =
        (this[name] as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull

    private fun JsonObject.flag(name: String): Boolean =
        (this[name] as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull == true

    private fun sessionId(agent: JsonObject): String? =
        (agent["agent_session"] as? JsonObject)?.takeIf { it.string("kind") == "id" }?.string("value")

    private fun JsonObject.string(name: String): String? =
        (this[name] as? JsonPrimitive)?.stringOrNull()

    private companion object {
        const val PANE_READ_LINES = "50"
    }
}
