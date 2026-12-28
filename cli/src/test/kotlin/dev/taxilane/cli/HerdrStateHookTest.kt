package dev.taxilane.cli

import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakeHerdrConfigSource
import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.io.BackgroundCommandLauncher
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AppLanguage
import dev.taxilane.domain.usecase.HerdrAgentStateReporter
import dev.taxilane.domain.usecase.HerdrWatchClaims
import dev.taxilane.domain.usecase.HerdrSidebarColors
import dev.taxilane.engine.fakeEnginePorts
import dev.taxilane.infrastructure.HostNotificationSetup
import dev.taxilane.infrastructure.TaxilaneFiles
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class HerdrStateHookTest {

    private val started = mutableListOf<List<String>>()
    private val launcher = object : BackgroundCommandLauncher {
        override fun startInBackground(arguments: List<String>) {
            started += arguments
        }
    }
    private val environment = mapOf("HERDR_ENV" to "1", "HERDR_PANE_ID" to "w1:p2")
    private fun hook(nested: Boolean = false) =
        HerdrStateHook(HerdrAgentStateReporter(FakeHerdrClient(), { AppLanguage.ENGLISH }, HerdrWatchClaims(InMemoryFileManager(), "/home/dev/.taxilane/herdr-watches"), { false }), HerdrSidebarColors(FakeHerdrClient(), FakeHerdrConfigSource(), InMemoryFileManager(), "/home/dev") {}, environment::get, launcher) { nested }

    @Test
    fun `a report without a known Claude process carries no pid`() {
        hook(nested = true).start(AgentState.DONE, "session-1", { null }, 42)

        assertEquals(listOf(listOf("hook", "herdr-state", "w1:p2", "--seq", "42", "--session", "session-1", "--state", "done")), started)
    }

    @Test
    fun `a Claude session started by another Claude doesn't report to the pane it inherited`() {
        hook(nested = true).start(AgentState.DONE, "session-1", { 4242 }, 42)
        hook(nested = true).start(null, "session-1", { 4242 }, 43)

        assertEquals(emptyList(), started)
    }

    private fun flagsFor(state: AgentState, input: String): List<String> {
        started.clear()
        hook().start(state, "session-1", { null }, 42, Json.parseToJsonElement(input).jsonObject)
        return started.single().drop(9)
    }

    @Test
    fun `a permission prompt and an idle prompt are told apart from the other notifications`() {
        assertEquals(listOf("--idle-prompt"), flagsFor(AgentState.DONE, """{"notification_type":"idle_prompt"}"""))
        assertEquals(listOf("--permission-prompt"), flagsFor(AgentState.BLOCKED, """{"notification_type":"permission_prompt"}"""))
        assertEquals(emptyList(), flagsFor(AgentState.BLOCKED, """{"notification_type":"elicitation_dialog"}"""))
        assertEquals(emptyList(), flagsFor(AgentState.BLOCKED, "{}"))
        assertEquals(emptyList(), flagsFor(AgentState.WORKING, """{"notification_type":"permission_prompt"}"""))
    }

    @Test
    fun `a turn that ends with a subagent running says so`() {
        assertEquals(listOf("--background-agents"), flagsFor(AgentState.DONE, """{"background_tasks":[{"type":"shell","status":"running"},{"type":"subagent","status":"running"}]}"""))
        assertEquals(emptyList(), flagsFor(AgentState.DONE, """{"background_tasks":[{"type":"subagent","status":"completed"}]}"""))
        assertEquals(emptyList(), flagsFor(AgentState.DONE, """{"background_tasks":[{"type":"shell","status":"running"}]}"""))
    }

    @Test
    fun `a turn whose background tasks are missing or malformed says nothing about them`() {
        listOf("{}", """{"background_tasks":[]}""", """{"background_tasks":"none"}""", """{"background_tasks":["subagent",{"type":["subagent"]},{}]}""").forEach {
            assertEquals(emptyList(), flagsFor(AgentState.DONE, it), it)
        }
    }

    @Test
    fun `reports with a read-only Herdr config leave one entry in the diagnostics log`() = runTest {
        val home = Files.createTempDirectory("herdr-read-only").toFile()
        val environment = hostEnvironment(home.path)
        val config = "/home/dev/.config/herdr/config.toml"
        val files = InMemoryFileManager().apply { writeText(config, "[ui]\n") }
        files.readOnly += config
        val herdr = FakeHerdrClient()
        val ports = fakeEnginePorts(fileManager = files, herdr = herdr)
        val setup = HostNotificationSetup(environment, TaxilaneFiles(home.path), ports.executor)

        repeat(3) { herdrStateHook(ports, environment, setup, "/home/dev/.taxilane/herdr-watches").run(HookHerdrState("w1:p2", it + 1L, AgentState.DONE)) }
        val logged = File(home, ".taxilane/logs/diagnostics.log").readLines()
        home.deleteRecursively()

        assertEquals(1, logged.count { "BACKGROUND_TASK" in it && "sidebar colours" in it }, logged.toString())
        assertEquals(3, herdr.reportedMetadata.size)
        assertEquals(0, herdr.configReloads)
    }

    @Test
    fun `a read-only Herdr config without a diagnostics log doesn't stop the report`() = runTest {
        val config = "/home/dev/.config/herdr/config.toml"
        val files = InMemoryFileManager().apply { writeText(config, "[ui]\n") }
        files.readOnly += config
        val herdr = FakeHerdrClient()

        herdrStateHook(fakeEnginePorts(fileManager = files, herdr = herdr), hostEnvironment("/home/dev"), null, "/home/dev/.taxilane/herdr-watches").run(HookHerdrState("w1:p2", 1, AgentState.DONE))

        assertEquals(1, herdr.reportedMetadata.size)
        assertEquals("read-only", files.readText("/home/dev/.taxilane/herdr-sidebar-colors"))
    }
}
