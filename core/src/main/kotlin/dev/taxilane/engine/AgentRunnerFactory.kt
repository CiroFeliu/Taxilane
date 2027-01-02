package dev.taxilane.engine

import dev.taxilane.domain.io.AgentRunner
import dev.taxilane.domain.io.ProcessEnvironmentReader
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.canonicalDirectory
import dev.taxilane.domain.usecase.ClaudeSessionNaming
import dev.taxilane.domain.usecase.HerdrAgentLauncher
import dev.taxilane.domain.usecase.HerdrAgentRunner
import dev.taxilane.domain.usecase.HerdrAppAgentLauncher
import dev.taxilane.domain.usecase.HerdrAppAgentRunner
import dev.taxilane.domain.usecase.OrcaAgentLauncher
import dev.taxilane.domain.usecase.OrcaAgentRunner
import dev.taxilane.domain.usecase.OrcaDeviceLookups
import kotlin.time.Duration

class AgentRunnerFactory(
    private val engine: TaxilaneEngine,
    private val processEnvironment: ProcessEnvironmentReader,
    private val agentStartTimeout: Duration,
    private val isClaudeProcessAlive: (Long) -> Boolean,
    private val isWindows: Boolean,
) {
    private val ports = engine.ports

    fun create(id: RunnerId, takesFocus: Boolean): AgentRunner = when (id) {
        RunnerId.HERDR -> herdr(takesFocus)
        RunnerId.ORCA -> orca(takesFocus)
        RunnerId.HERDR_APP -> herdrApp(takesFocus)
    }

    fun herdr(takesFocus: Boolean): HerdrAgentRunner = HerdrAgentRunner(ports.herdr, engine.resolveEnvironment, herdrLauncher(takesFocus))

    fun orca(takesFocus: Boolean): OrcaAgentRunner = OrcaAgentRunner(
        ports.orca,
        engine.resolveEnvironment,
        OrcaAgentLauncher(ports.orca, sessionNaming(), timeout = agentStartTimeout, takesFocus = takesFocus),
        usesPowerShell = isWindows,
        devices = OrcaDeviceLookups(
            runningEmulator = engine.readEmulatorStates::runningSerial,
            runningSimulator = engine.readSimulatorStates::runningUdid,
            heldPhysicalDevice = engine.physicalDeviceLedger::connectedAndroidSerial,
        ),
    )

    fun herdrApp(takesFocus: Boolean): HerdrAppAgentRunner = HerdrAppAgentRunner(
        ports.herdrApp,
        engine.resolveEnvironment,
        HerdrAppAgentLauncher(
            ports.herdrApp,
            sessionNaming(),
            isWindows,
            timeout = agentStartTimeout,
            takesFocus = takesFocus,
            hasGitEntry = { folder -> ports.fileManager.exists("$folder/.git") },
            canonical = ::canonicalDirectory,
        ),
    )

    private fun sessionNaming() =
        ClaudeSessionNaming(ports.claudeSessions, isClaudeProcessAlive, agentStartTimeout, processEnvironment = processEnvironment)

    private fun herdrLauncher(takesFocus: Boolean) =
        HerdrAgentLauncher(
            ports.herdr,
            agentStartTimeout,
            registry = ports.claudeSessions,
            isClaudeProcessAlive = isClaudeProcessAlive,
            usesPowerShell = isWindows,
            takesFocus = takesFocus,
        )
}
