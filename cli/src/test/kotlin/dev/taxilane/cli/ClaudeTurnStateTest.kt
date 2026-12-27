package dev.taxilane.cli

import dev.taxilane.domain.model.AgentState
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ClaudeTurnStateTest {

    private val documented = mapOf(
        "permission_prompt" to AgentState.BLOCKED,
        "elicitation_dialog" to AgentState.BLOCKED,
        "elicitation_url_dialog" to AgentState.BLOCKED,
        "agent_needs_input" to AgentState.BLOCKED,
        "quota_auto_resume_stale" to AgentState.BLOCKED,
        "quota_auto_resume_disabled" to AgentState.BLOCKED,
        "idle_prompt" to AgentState.DONE,
        "auth_success" to null,
        "auth_storage_failure" to null,
        "elicitation_complete" to null,
        "elicitation_response" to null,
        "agent_completed" to null,
        "quota_auto_resume_fired" to null,
        "plugin_notification" to null,
    )

    private fun stateOf(event: String, input: String = "{}") = claudeStateOf(event, Json.parseToJsonElement(input).jsonObject)

    @Test
    fun `each documented notification means what Claude Code's reference says`() {
        val states = documented.mapValues { (type, _) -> stateOf("Notification", """{"notification_type":"$type"}""") }

        assertEquals(documented, states)
    }

    @Test
    fun `a notification of an unknown type or without one needs you`() {
        assertEquals(AgentState.BLOCKED, stateOf("Notification", """{"notification_type":"added_later"}"""))
        assertEquals(AgentState.BLOCKED, stateOf("Notification", """{"notification_type":["agent_completed"]}"""))
        assertEquals(AgentState.BLOCKED, stateOf("Notification"))
    }

    @Test
    fun `a prompt works, a stop is done and other events say nothing`() {
        assertEquals(AgentState.WORKING, stateOf("UserPromptSubmit"))
        assertEquals(AgentState.DONE, stateOf("Stop"))
        assertNull(stateOf("SubagentStop"))
    }
}
