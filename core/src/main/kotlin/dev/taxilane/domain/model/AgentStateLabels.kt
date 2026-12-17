package dev.taxilane.domain.model

object AgentStateLabels {

    fun of(state: AgentState, language: AppLanguage): String = when (language) {
        AppLanguage.ENGLISH -> english(state)
        AppLanguage.SPANISH -> spanish(state)
    }

    fun unknown(language: AppLanguage): String = when (language) {
        AppLanguage.ENGLISH -> "unknown"
        AppLanguage.SPANISH -> "desconocido"
    }

    private fun english(state: AgentState): String = when (state) {
        AgentState.BLOCKED -> "needs you"
        AgentState.DONE -> "done"
        AgentState.WORKING -> "working"
        AgentState.BACKGROUND -> "in background"
        AgentState.IDLE -> "idle"
    }

    private fun spanish(state: AgentState): String = when (state) {
        AgentState.BLOCKED -> "te necesita"
        AgentState.DONE -> "terminado"
        AgentState.WORKING -> "trabajando"
        AgentState.BACKGROUND -> "en segundo plano"
        AgentState.IDLE -> "inactivo"
    }
}
