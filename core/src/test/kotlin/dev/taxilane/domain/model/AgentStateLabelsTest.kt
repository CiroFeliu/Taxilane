package dev.taxilane.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals

class AgentStateLabelsTest {

    @Test
    fun `every state has its label in English`() {
        assertEquals(
            listOf("working", "needs you", "done", "idle", "in background"),
            AgentState.entries.map { AgentStateLabels.of(it, AppLanguage.ENGLISH) },
        )
    }

    @Test
    fun `every state has its label in Spanish`() {
        assertEquals(
            listOf("trabajando", "te necesita", "terminado", "inactivo", "en segundo plano"),
            AgentState.entries.map { AgentStateLabels.of(it, AppLanguage.SPANISH) },
        )
    }

    @Test
    fun `the visible agent name joins the agent and its label`() {
        assertEquals("claude · needs you", HerdrPaneMetadata("w1:p1", "claude", "needs you", 1).displayAgent)
    }
}
