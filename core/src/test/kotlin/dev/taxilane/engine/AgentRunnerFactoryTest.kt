package dev.taxilane.engine

import dev.taxilane.domain.FakeHerdrAppClient
import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakeOrcaClient
import dev.taxilane.domain.io.ProcessEnvironmentReader
import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.MultirepoDeclaration
import dev.taxilane.domain.model.RunnerId
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

class AgentRunnerFactoryTest {

    private val herdr = FakeHerdrClient()
    private val noEnvironment = object : ProcessEnvironmentReader {
        override suspend fun variable(pid: Long, name: String): String? = null
    }
    private val factory = AgentRunnerFactory(
        TaxilaneEngine(fakeEnginePorts(herdr = herdr, orca = FakeOrcaClient(installed = false)).copy(herdrApp = FakeHerdrAppClient())),
        noEnvironment,
        agentStartTimeout = 1.seconds,
        isClaudeProcessAlive = { true },
        isWindows = false,
    )

    @Test
    fun `each runner is created over its own client`() {
        val runners = RunnerId.entries.associateWith { factory.create(it, takesFocus = true) }

        assertEquals(RunnerId.entries, runners.values.map { it.id })
        assertEquals(listOf(RunnerId.HERDR, RunnerId.HERDR_APP), runners.filterValues { it.isInstalled() }.keys.toList())
    }

    @Test
    fun `the Herdr runner takes the focus only when asked to`() = runTest {
        val multirepo = Multirepo("/home/dev/projects/product", MultirepoDeclaration(), localAgent = AgentLaunchConfig(agentCommand = "codex", useHeadroom = false))

        listOf(true, false).forEach { factory.create(RunnerId.HERDR, takesFocus = it).openMultirepoAgent(multirepo).getOrThrow() }

        assertEquals(listOf(true, false), herdr.focusRequests)
    }
}
