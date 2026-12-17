package dev.taxilane.domain.model

object HerdrSidebarLayout {

    private val styles = listOf(
        AgentState.BLOCKED to "fg = \"#f5a524\", bold = true",
        AgentState.DONE to "fg = \"#4ade80\"",
        AgentState.BACKGROUND to "fg = \"#60a5fa\"",
        AgentState.WORKING to "dim = true",
    )

    private val rules: String = styles
        .flatMap { (state, style) -> AppLanguage.entries.map { "{ equals = \"${AgentStateLabels.of(state, it)}\", $style }" } }
        .joinToString(", ")

    val block: String = listOf(
        "# Added by Taxilane to colour its agent states. Delete this block to go back to Herdr's layout; Taxilane won't add it again.",
        "[ui.sidebar.agents]",
        "rows = [",
        "  [\"state_icon\", \"machine\", \"workspace\", \"tab\"],",
        "  [\"agent\"],",
        "  [{ token = \"state_text\", rules = [$rules] }],",
        "]",
    ).joinToString("\n")
}
