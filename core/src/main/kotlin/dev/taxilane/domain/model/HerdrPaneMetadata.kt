package dev.taxilane.domain.model

data class HerdrPaneMetadata(val paneId: String, val agent: String, val label: String, val sequence: Long) {

    val displayAgent: String get() = "$agent · $label"

    companion object {
        const val SOURCE = "taxilane"
        val STATUSES: List<String> = listOf("idle", "working", "blocked", "done", "unknown")
    }
}
