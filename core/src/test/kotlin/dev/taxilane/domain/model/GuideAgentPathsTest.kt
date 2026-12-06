package dev.taxilane.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals

class GuideAgentPathsTest {

    private val home = "/home/dev"

    @Test
    fun `codex uses CODEX_HOME when it is set`() {
        assertEquals("/opt/codex/AGENTS.md", GuideAgentPaths.codex("/opt/codex/", home))
        assertEquals("/opt/codex/AGENTS.md", GuideAgentPaths.forAgent(GuideAgentPaths.CODEX, "/opt/codex", home))
    }

    @Test
    fun `codex falls back to the home folder when CODEX_HOME is unset or blank`() {
        assertEquals("/home/dev/.codex/AGENTS.md", GuideAgentPaths.codex(null, home))
        assertEquals("/home/dev/.codex/AGENTS.md", GuideAgentPaths.codex("  ", home))
    }

    @Test
    fun `gemini lives in the home folder`() {
        assertEquals("/home/dev/.gemini/GEMINI.md", GuideAgentPaths.gemini(home))
        assertEquals("/home/dev/.gemini/GEMINI.md", GuideAgentPaths.forAgent(GuideAgentPaths.GEMINI, "/opt/codex", home))
    }

    @Test
    fun `both agents are listed`() {
        assertEquals(listOf("codex", "gemini"), GuideAgentPaths.agents)
    }
}
