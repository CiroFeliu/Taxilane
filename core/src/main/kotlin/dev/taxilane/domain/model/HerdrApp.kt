package dev.taxilane.domain.model

const val HERDR_APP_START_SECONDS = 30

data class HerdrAppTerminal(
    val address: String,
    val folder: String,
    val state: AgentState? = null,
    val shownAs: String? = null,
    val agent: String? = null,
) {
    val shownInApp: Boolean get() = shownAs != null

    val hasLiveAgent: Boolean get() = state != null
}

data class HerdrAppSpace(val id: String, val name: String?, val folder: String?, val terminals: List<String>)

data class HerdrAppLaunch(val space: String, val tab: String, val terminal: String)

internal fun insideFolder(path: String, root: String): Boolean = isInsideDirectory(canonicalDirectory(path), canonicalDirectory(root))
