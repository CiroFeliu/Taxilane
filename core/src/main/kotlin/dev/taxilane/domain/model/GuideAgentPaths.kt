package dev.taxilane.domain.model

object GuideAgentPaths {

    const val CODEX = "codex"
    const val GEMINI = "gemini"
    const val CODEX_HOME = "CODEX_HOME"

    val agents: List<String> = listOf(CODEX, GEMINI)

    fun codex(codexHome: String?, home: String): String =
        (codexHome?.takeIf { it.isNotBlank() } ?: "$home/.codex").trimEnd('/') + "/AGENTS.md"

    fun gemini(home: String): String = "$home/.gemini/GEMINI.md"

    fun forAgent(agent: String, codexHome: String?, home: String): String =
        if (agent == CODEX) codex(codexHome, home) else gemini(home)
}
