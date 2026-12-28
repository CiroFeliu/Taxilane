package dev.taxilane.domain

import dev.taxilane.domain.io.HerdrAppClient
import dev.taxilane.domain.model.AgentLaunchLine
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.HerdrAppLaunch
import dev.taxilane.domain.model.HerdrAppSpace
import dev.taxilane.domain.model.HerdrAppTerminal

class FakeHerdrAppClient(
    private val installed: Boolean = true,
    var coreRunning: Boolean = true,
    var windowRunning: Boolean = true,
    private val startsWindow: Boolean = true,
    terminals: List<HerdrAppTerminal> = emptyList(),
    spaces: List<HerdrAppSpace> = emptyList(),
    private val startsAgents: Boolean = true,
    private val agentReportsAfterReads: Int = 0,
    private val failure: Throwable? = null,
    var readFailure: Throwable? = null,
    private val closeFailures: Map<String, Throwable> = emptyMap(),
) : HerdrAppClient {

    data class Launched(val kind: String, val target: String, val folder: String, val argv: List<String>)

    private val liveTerminals = terminals.toMutableList()
    private val liveSpaces = spaces.toMutableList()
    private val pendingAgents = mutableMapOf<String, Int>()
    private var nextId = 1

    val launched = mutableListOf<Launched>()
    val focused = mutableListOf<String>()
    val focusRequests = mutableListOf<Boolean>()
    val closedSpaces = mutableListOf<String>()
    val killed = mutableListOf<String>()
    val events = mutableListOf<String>()
    var windowStarts = 0
        private set
    var terminalReads = 0
        private set
    var spaceReads = 0
        private set

    val currentTerminals: List<HerdrAppTerminal> get() = liveTerminals.toList()

    val currentSpaces: List<HerdrAppSpace> get() = liveSpaces.toList()

    override fun isInstalled(): Boolean = installed

    override fun location(): String? = if (installed) "/home/user/.local/bin/herdr-app" else null

    override suspend fun coreRunning(): Boolean {
        events += "coreRunning"
        return coreRunning
    }

    override suspend fun windowRunning(): Boolean {
        events += "windowRunning"
        return windowRunning
    }

    override suspend fun startWindow() {
        events += "startWindow"
        windowStarts++
        failure?.let { throw it }
        if (startsWindow) {
            windowRunning = true
            coreRunning = true
        }
    }

    override suspend fun terminals(): List<HerdrAppTerminal> {
        events += "terminals"
        terminalReads++
        readFailure?.let { throw it }
        pendingAgents.entries.toList().forEach { (address, reads) ->
            if (reads <= 0) {
                pendingAgents.remove(address)
                report(address)
            } else {
                pendingAgents[address] = reads - 1
            }
        }
        return liveTerminals.toList()
    }

    override suspend fun spaces(): List<HerdrAppSpace> {
        events += "spaces"
        spaceReads++
        readFailure?.let { throw it }
        return liveSpaces.toList()
    }

    override suspend fun newSpace(name: String, folder: String, shell: List<String>, line: AgentLaunchLine, focus: Boolean): HerdrAppLaunch {
        focusRequests += focus
        events += "newSpace $name"
        failure?.let { throw it }
        val launch = HerdrAppLaunch("sp${nextId}", "tb${nextId}", "t${100 + nextId}")
        nextId++
        liveSpaces += HerdrAppSpace(launch.space, name, folder, listOf(launch.terminal))
        addTerminal(launch, folder, "$name / 1")
        launched += Launched("space", name, folder, shell + line.text)
        return launch
    }

    override suspend fun newTab(space: String, folder: String, shell: List<String>, line: AgentLaunchLine, focus: Boolean): HerdrAppLaunch {
        focusRequests += focus
        events += "newTab $space"
        failure?.let { throw it }
        val launch = HerdrAppLaunch(space, "tb${nextId}", "t${100 + nextId}")
        nextId++
        val index = liveSpaces.indexOfFirst { it.id == space }
        if (index >= 0) liveSpaces[index] = liveSpaces[index].let { it.copy(terminals = it.terminals + launch.terminal) }
        addTerminal(launch, folder, "$space / tab")
        launched += Launched("tab", space, folder, shell + line.text)
        return launch
    }

    override suspend fun focusAgent(terminal: String) {
        events += "focus $terminal"
        failure?.let { throw it }
        focused += terminal
    }

    override suspend fun closeSpace(space: String) {
        events += "closeSpace $space"
        closeFailures[space]?.let { throw it }
        val closed = liveSpaces.firstOrNull { it.id == space }
        liveSpaces.removeAll { it.id == space }
        liveTerminals.removeAll { closed != null && it.address in closed.terminals }
        closedSpaces += space
    }

    override suspend fun killTerminal(terminal: String) {
        events += "kill $terminal"
        closeFailures[terminal]?.let { throw it }
        liveTerminals.removeAll { it.address == terminal }
        killed += terminal
    }

    private fun addTerminal(launch: HerdrAppLaunch, folder: String, shownAs: String) {
        liveTerminals += HerdrAppTerminal(launch.terminal, folder, shownAs = shownAs, agent = "sh")
        if (!startsAgents) return
        if (agentReportsAfterReads == 0) report(launch.terminal) else pendingAgents[launch.terminal] = agentReportsAfterReads - 1
    }

    private fun report(address: String) {
        val index = liveTerminals.indexOfFirst { it.address == address }
        if (index >= 0) liveTerminals[index] = liveTerminals[index].copy(state = AgentState.IDLE)
    }
}
