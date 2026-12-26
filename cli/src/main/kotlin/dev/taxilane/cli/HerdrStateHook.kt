package dev.taxilane.cli

import dev.taxilane.domain.io.BackgroundCommandLauncher
import dev.taxilane.domain.io.EnginePorts
import dev.taxilane.domain.io.HostEnvironment
import dev.taxilane.domain.io.NotificationSetup
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AppLanguage
import dev.taxilane.domain.model.DiagnosticEntry
import dev.taxilane.domain.model.DiagnosticKind
import dev.taxilane.domain.model.runSuspendCatching
import dev.taxilane.domain.usecase.ClaudeBackgroundShells
import dev.taxilane.domain.usecase.HerdrAgentStateReporter
import dev.taxilane.domain.usecase.HerdrHookReport
import dev.taxilane.domain.usecase.HerdrSidebarColors
import java.time.Instant
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

data class HookHerdrState(
    val pane: String,
    val sequence: Long,
    val state: AgentState? = null,
    val claudePid: Long? = null,
    val session: String? = null,
    val permissionPrompt: Boolean = false,
    val backgroundAgents: Boolean = false,
    val idlePrompt: Boolean = false,
) : CliCommand

private const val PERMISSION_PROMPT = "--permission-prompt"
private const val BACKGROUND_AGENTS = "--background-agents"
private const val IDLE_PROMPT = "--idle-prompt"

internal fun parseHookHerdrState(rest: List<String>): HookHerdrState {
    val remaining = ArrayDeque(rest)
    var pane: String? = null
    var sequence: Long? = null
    var state: AgentState? = null
    var pid: Long? = null
    var session: String? = null
    var clear = false
    var permissionPrompt = false
    var backgroundAgents = false
    var idlePrompt = false
    while (remaining.isNotEmpty()) {
        when (val argument = remaining.removeFirst()) {
            "--seq" -> sequence = number(argument, remaining.valueOf(argument))
            "--pid" -> pid = number(argument, remaining.valueOf(argument))
            "--state" -> state = stateNamed(remaining.valueOf(argument))
            "--session" -> session = remaining.valueOf(argument)
            "--clear" -> clear = true
            PERMISSION_PROMPT -> permissionPrompt = true
            BACKGROUND_AGENTS -> backgroundAgents = true
            IDLE_PROMPT -> idlePrompt = true
            else -> pane = onlyPane(pane, argument)
        }
    }
    if (pane == null || sequence == null || (state == null) == !clear) {
        throw UsageException("'hook herdr-state' needs a Herdr pane, --seq and either --state or --clear")
    }
    return HookHerdrState(pane, sequence, state, pid, session, permissionPrompt, backgroundAgents, idlePrompt)
}

private fun onlyPane(pane: String?, argument: String): String {
    if (argument.startsWith("-")) throw UsageException("unknown option '$argument' for 'hook herdr-state'")
    if (pane != null) throw UsageException("'hook herdr-state' takes a single pane, got '$pane' and '$argument'")
    return argument
}

private fun number(option: String, value: String): Long =
    value.toLongOrNull() ?: throw UsageException("'$option' needs a number, got '$value'")

private fun stateNamed(name: String): AgentState =
    AgentState.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
        ?: throw UsageException("unknown state '$name' for 'hook herdr-state', expected ${AgentState.entries.joinToString(", ") { it.name.lowercase() }}")

internal fun herdrStateHook(ports: EnginePorts, environment: HostEnvironment, setup: NotificationSetup?) =
    HerdrStateHook(
        HerdrAgentStateReporter(ports.herdr, { if (setup == null) AppLanguage.ENGLISH else setup.language.load() }, ClaudeBackgroundShells(ports.executor)::runningFor),
        HerdrSidebarColors(ports.herdr, ports.herdrConfig, ports.fileManager, environment.home) { path -> setup.recordReadOnlyConfig(path) },
        environment::variable,
        setup,
    )

private fun NotificationSetup?.recordReadOnlyConfig(path: String) {
    if (this != null) diagnostics.record(DiagnosticEntry(Instant.now(), DiagnosticKind.BACKGROUND_TASK, "Herdr's sidebar colours weren't added because its config can't be written: $path"))
}

internal class HerdrStateHook(
    private val reporter: HerdrAgentStateReporter,
    private val colors: HerdrSidebarColors,
    private val variable: (String) -> String?,
    private val launcher: BackgroundCommandLauncher?,
    private val nestedInClaude: (Long) -> Boolean = ::hasClaudeAncestor,
) {

    fun start(state: AgentState?, sessionId: String, claudePid: () -> Long?, sequence: Long, input: JsonObject = JsonObject(emptyMap())) {
        val pane = variable(HERDR_PANE_ID)?.takeIf { it.isNotBlank() && variable(HERDR_ENV) == INSIDE_HERDR } ?: return
        val pid = claudePid()
        val report = if (state == null) listOf(CLEAR) else listOf("--state", state.name.lowercase()) + pid?.let { listOf("--pid", it.toString()) }.orEmpty() + waits(state, input)
        if (pid == null || !nestedInClaude(pid)) launcher?.startInBackground(listOf("hook", "herdr-state", pane, "--seq", sequence.toString(), "--session", sessionId) + report)
    }

    suspend fun run(command: HookHerdrState): Int {
        runSuspendCatching { colors.addOnce() }
        runSuspendCatching { reporter.report(command.report()) }
        return EXIT_OK
    }

    private fun HookHerdrState.report() = HerdrHookReport(pane, session, state, claudePid, sequence, permissionPrompt, backgroundAgents, idlePrompt)

    private fun waits(state: AgentState, input: JsonObject): List<String> = when {
        state == AgentState.BLOCKED && input.text("notification_type") == "permission_prompt" -> listOf(PERMISSION_PROMPT)
        state == AgentState.DONE && hasRunningSubagent(input) -> listOf(BACKGROUND_AGENTS)
        state == AgentState.DONE && input.text("notification_type") == "idle_prompt" -> listOf(IDLE_PROMPT)
        else -> emptyList()
    }

    private fun hasRunningSubagent(input: JsonObject): Boolean =
        (input["background_tasks"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>().any { it.text("type") == "subagent" && it.text("status") == "running" }

    private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.content

    private companion object {
        const val EXIT_OK = 0
        const val HERDR_ENV = "HERDR_ENV"
        const val HERDR_PANE_ID = "HERDR_PANE_ID"
        const val INSIDE_HERDR = "1"
        const val CLEAR = "--clear"
    }
}
