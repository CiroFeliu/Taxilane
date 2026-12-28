package dev.taxilane.cli

import dev.taxilane.domain.model.AgentState
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private val INFORMATIVE_NOTIFICATIONS = setOf(
    "auth_success",
    "auth_storage_failure",
    "elicitation_complete",
    "elicitation_response",
    "agent_completed",
    "quota_auto_resume_fired",
    "plugin_notification",
)

internal fun claudeStateOf(event: String, input: JsonObject): AgentState? = when (event) {
    "UserPromptSubmit" -> AgentState.WORKING
    "Stop" -> AgentState.DONE
    "Notification" -> when (input.notificationType()) {
        "idle_prompt" -> AgentState.DONE
        in INFORMATIVE_NOTIFICATIONS -> null
        else -> AgentState.BLOCKED
    }
    else -> null
}

internal fun JsonObject.startsSession(): Boolean = text("source") != "compact"

internal fun JsonObject.notificationType(): String? = text("notification_type")

internal fun JsonObject.hasRunningSubagent(): Boolean =
    (this["background_tasks"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>().any { it.text("type") == "subagent" && it.text("status") == "running" }

private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.content
