package dev.taxilane.infrastructure

import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.HerdrAppClient
import dev.taxilane.domain.model.AgentLaunchLine
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.HerdrAppError
import dev.taxilane.domain.model.HerdrAppLaunch
import dev.taxilane.domain.model.HerdrAppSpace
import dev.taxilane.domain.model.HerdrAppTerminal
import dev.taxilane.domain.model.runSuspendCatching
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.add
import java.io.File
import java.io.IOException

class CliHerdrAppClient(
    private val executor: ShellCommandExecutor,
    private val findExecutable: (String) -> String?,
    private val home: String,
    private val variable: (String) -> String?,
    private val osName: String,
    private val isFile: (String) -> Boolean = { File(it).isFile },
    private val socketAccepts: (String) -> Boolean = ::unixSocketAccepts,
    private val launch: (List<String>) -> Unit = ::launchDetachedProcess,
) : HerdrAppClient {

    override fun isInstalled(): Boolean = appOrNull() != null && coreOrNull() != null

    override fun location(): String? = appOrNull()?.takeIf { coreOrNull() != null }

    override suspend fun coreRunning(): Boolean {
        if (coreOrNull() == null) return false
        if (!isWindows()) return socketAccepts(coreSocket())
        return runSuspendCatching { execute(listOf(core(), "server", "status", "--json")).isSuccess }.getOrDefault(false)
    }

    override suspend fun windowRunning(): Boolean {
        if (appOrNull() == null) return false
        return runSuspendCatching { execute(listOf(app(), "status")).isSuccess }.getOrDefault(false)
    }

    override suspend fun startWindow() = launchWindow()

    private fun launchWindow() {
        try {
            launch(listOf(app()))
        } catch (error: IOException) {
            throw HerdrAppError.NotStarted
        }
    }

    override suspend fun terminals(): List<HerdrAppTerminal> {
        val command = listOf(core(), "ls", "--json")
        val terminals = run(command)["terminals"] as? JsonArray ?: throw unexpectedResponse(command)
        return terminals.filterIsInstance<JsonObject>().mapNotNull(::terminal)
    }

    override suspend fun spaces(): List<HerdrAppSpace> {
        val command = listOf(app(), "ls")
        val spaces = run(command)["spaces"] as? JsonArray ?: throw unexpectedResponse(command)
        return spaces.filterIsInstance<JsonObject>().mapNotNull(::space)
    }

    override suspend fun newSpace(name: String, folder: String, shell: List<String>, line: AgentLaunchLine, focus: Boolean): HerdrAppLaunch =
        launched(line) { appCommand("space.new", "--name", name, "--folder", folder, "--argv", argvJson(shell + it), "--focus", focus.toString()) }

    override suspend fun newTab(space: String, folder: String, shell: List<String>, line: AgentLaunchLine, focus: Boolean): HerdrAppLaunch =
        launched(line) { appCommand("tab.new", "--space", space, "--folder", folder, "--argv", argvJson(shell + it), "--focus", focus.toString()) }

    override suspend fun focusAgent(terminal: String) {
        run(appCommand("agent.focus", "--terminal", terminal))
    }

    override suspend fun closeSpace(space: String) {
        run(appCommand("space.close", "--id", space, "--confirmed", "true"))
    }

    override suspend fun killTerminal(terminal: String) {
        run(listOf(core(), "kill", terminal, "--json"))
    }

    fun coreSocket(): String {
        variable(HC_SOCKET)?.takeIf { it.isNotBlank() }?.let { return it }
        val state = variable(XDG_STATE_HOME)?.takeIf { it.isNotBlank() } ?: "$home/.local/state"
        val session = variable(HC_SESSION)?.takeIf { it.isNotBlank() } ?: DEFAULT_SESSION
        return "$state/herdr-core/$session/$session.sock"
    }

    private fun appCommand(name: String, vararg arguments: String): List<String> = listOf(app(), "do", name) + arguments

    private fun argvJson(argv: List<String>): String = buildJsonArray { argv.forEach { add(it) } }.toString()

    private suspend fun launched(line: AgentLaunchLine, commandFor: (String) -> List<String>): HerdrAppLaunch {
        val command = commandFor(line.shown)
        val response = run(commandFor(line.text), command, HiddenValues.of(line))
        val space = response.string("space")
        val tab = response.string("tab")
        val terminal = response.string("terminal")
        if (space == null || tab == null || terminal == null) throw unexpectedResponse(command)
        return HerdrAppLaunch(space, tab, terminal)
    }

    private fun terminal(row: JsonObject): HerdrAppTerminal? {
        val address = row.string("address") ?: return null
        val folder = row.string("cwd") ?: return null
        if (row.string("state").let { it != null && it != LIVE }) return null
        return HerdrAppTerminal(address, folder, agentState(row.string("status")), row.string("where"), row.string("agent")?.let(::agentName))
    }

    private fun space(row: JsonObject): HerdrAppSpace? {
        val id = row.string("id") ?: return null
        val terminals = (row["tabs"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>().flatMap { tab ->
            (tab["terminals"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>().mapNotNull { it.string("terminal") }
        }
        return HerdrAppSpace(id, row.string("name"), row.string("folder"), terminals)
    }

    private fun agentName(appName: String): String = if (appName == APP_CLAUDE) CLAUDE else appName

    private fun agentState(status: String?): AgentState? = when (status) {
        "working" -> AgentState.WORKING
        "blocked", "error" -> AgentState.BLOCKED
        "done" -> AgentState.DONE
        "idle" -> AgentState.IDLE
        else -> null
    }

    private suspend fun run(command: List<String>, shown: List<String> = command, values: HiddenValues = HiddenValues.NONE): JsonObject {
        val result = execute(command, shown)
        val response = parse(result.stdout)
        val error = errorMessage(response) ?: errorMessage(parse(result.stderr))
        if (!result.isSuccess || error != null) {
            val explanation = error ?: result.stderr.trim().ifBlank { null }
            throw HerdrAppError.CommandFailed(shown, if (explanation == null) "exit code ${result.exitCode}" else values.hide(explanation))
        }
        return response ?: throw unexpectedResponse(shown)
    }

    private suspend fun execute(command: List<String>, shown: List<String> = command): CommandResult = try {
        executor.executeWithin(command, CommandTimeouts.LOCAL_TOOL)
    } catch (error: CommandExecutionException.TimedOut) {
        throw HerdrAppError.CommandFailed(shown, CommandExecutionException.TimedOut(shown, error.limit).message)
    } catch (error: CommandExecutionException) {
        throw HerdrAppError.NotInstalled
    }

    private fun parse(output: String): JsonObject? =
        output.takeIf { it.isNotBlank() }?.let { runSuspendCatching { Json.parseToJsonElement(it) as? JsonObject }.getOrNull() }

    private fun errorMessage(response: JsonObject?): String? = when (val error = response?.get("error")) {
        is JsonObject -> error.string("message")
        is JsonPrimitive -> error.text()
        else -> null
    }

    private fun unexpectedResponse(command: List<String>) =
        HerdrAppError.CommandFailed(command, "unexpected response from the Herdr app")

    private fun JsonObject.string(name: String): String? = (this[name] as? JsonPrimitive)?.text()

    private fun JsonPrimitive.text(): String? = takeIf { it.isString }?.content

    private fun app(): String = appOrNull() ?: throw HerdrAppError.NotInstalled

    private fun core(): String = coreOrNull() ?: throw HerdrAppError.NotInstalled

    private fun appOrNull(): String? = executable(APP)

    private fun coreOrNull(): String? = executable(CORE)

    private fun executable(name: String): String? {
        val file = if (isWindows()) "$name.exe" else name
        return findExecutable(file) ?: "$home/.local/bin/$file".takeIf(isFile)
    }

    private fun isWindows() = osName.startsWith("Windows", ignoreCase = true)

    private companion object {
        const val APP = "herdr-app"
        const val CORE = "hc"
        const val LIVE = "live"
        const val APP_CLAUDE = "claude-code"
        const val CLAUDE = "claude"
        const val HC_SOCKET = "HC_SOCKET"
        const val HC_SESSION = "HC_SESSION"
        const val XDG_STATE_HOME = "XDG_STATE_HOME"
        const val DEFAULT_SESSION = "default"
    }
}
