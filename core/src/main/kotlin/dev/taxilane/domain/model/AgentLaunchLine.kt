package dev.taxilane.domain.model

const val HIDDEN_VALUE = "<hidden>"

class AgentLaunchLine(val text: String, val shown: String, val values: List<String>) {

    override fun toString(): String = shown

    companion object {
        fun plain(text: String): AgentLaunchLine = AgentLaunchLine(text, text, emptyList())
    }
}
