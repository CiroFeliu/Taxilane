package dev.taxilane.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class AgentLaunchLineTest {

    private val variables = listOf("API_TOKEN" to "made-up-token-value-1234", "GREETING" to "it's made-up", "EMPTY" to "")

    @Test
    fun `a POSIX line runs with the values and shows the names without them`() {
        val line = EnvironmentCommand.launchLine(variables, "claude -n TASK-123", usesPowerShell = false)

        assertEquals(EnvironmentCommand.posix(variables, "claude -n TASK-123"), line.text)
        assertEquals("env 'API_TOKEN=<hidden>' 'GREETING=<hidden>' 'EMPTY=<hidden>' claude -n TASK-123", line.shown)
        assertEquals(listOf("made-up-token-value-1234", "it's made-up", "", "it'\\''s made-up"), line.values)
    }

    @Test
    fun `a PowerShell line runs with the values and shows the names without them`() {
        val line = EnvironmentCommand.launchLine(variables, "claude -n TASK-123", usesPowerShell = true)

        assertEquals(EnvironmentCommand.powershell(variables, "claude -n TASK-123"), line.text)
        assertEquals("\$env:API_TOKEN = '<hidden>'; \$env:GREETING = '<hidden>'; \$env:EMPTY = '<hidden>'; claude -n TASK-123", line.shown)
        assertEquals(listOf("made-up-token-value-1234", "it's made-up", "", "it''s made-up"), line.values)
    }

    @Test
    fun `a line without variables is the command in both shells`() {
        listOf(false, true).forEach { usesPowerShell ->
            val line = EnvironmentCommand.launchLine(emptyList(), "claude", usesPowerShell)

            assertEquals("claude", line.text)
            assertEquals("claude", line.shown)
            assertEquals(emptyList(), line.values)
        }
    }

    @Test
    fun `a plain line shows what it runs`() {
        val line = AgentLaunchLine.plain("claude -n TASK-123")

        assertEquals("claude -n TASK-123", line.text)
        assertEquals("claude -n TASK-123", line.shown)
        assertEquals(emptyList(), line.values)
    }

    @Test
    fun `printing a line never prints its values`() {
        val line = EnvironmentCommand.launchLine(variables, "claude", usesPowerShell = false)

        assertEquals(line.shown, "$line")
        assertFalse("made-up" in line.toString())
    }
}
