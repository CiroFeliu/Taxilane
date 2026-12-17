package dev.taxilane.domain.model

data class HerdrPaneMetadata(
    val paneId: String,
    val agent: String,
    val label: String?,
    val sequence: Long,
    val stateLabels: Map<String, String>,
) {

    constructor(paneId: String, agent: String, label: String, sequence: Long) : this(paneId, agent, label, sequence, STATUSES.associateWith { label })

    val displayAgent: String? get() = label?.let { "$agent · $it" }

    companion object {
        const val SOURCE = "taxilane"
        private val STATUSES: List<String> = listOf("idle", "working", "blocked", "done", "unknown")

        fun translated(paneId: String, agent: String, sequence: Long, language: AppLanguage): HerdrPaneMetadata {
            val states = mapOf("idle" to AgentState.IDLE, "working" to AgentState.WORKING, "blocked" to AgentState.BLOCKED, "done" to AgentState.DONE)
            val labels = states.mapValues { (_, state) -> AgentStateLabels.of(state, language) } + ("unknown" to AgentStateLabels.unknown(language))
            return HerdrPaneMetadata(paneId, agent, null, sequence, labels)
        }
    }
}
