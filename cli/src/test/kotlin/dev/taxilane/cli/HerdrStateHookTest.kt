package dev.taxilane.cli

import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakeHerdrConfigSource
import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.io.BackgroundCommandLauncher
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AppLanguage
import dev.taxilane.domain.usecase.HerdrAgentStateReporter
import dev.taxilane.domain.usecase.HerdrSidebarColors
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
        HerdrStateHook(HerdrAgentStateReporter(FakeHerdrClient(), { AppLanguage.ENGLISH }, { false }), HerdrSidebarColors(FakeHerdrClient(), FakeHerdrConfigSource(), InMemoryFileManager(), "/home/dev"), environment::get, launcher) { nested }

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
}
