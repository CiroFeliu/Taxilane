package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.RunningAgent
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

internal val scanOutOfTime = AgentDetection.of(emptyMap(), CommandExecutionException.TimedOut(listOf("ps"), 10.seconds))

internal fun workingIn(vararg paths: String): AgentDetection =
    AgentDetection.of(paths.associateWith { listOf(RunningAgent("claude", AgentState.WORKING)) })

class AgentDetectionTest {

    private val idle = mapOf("/projects/TASK-1" to listOf(RunningAgent("claude", AgentState.IDLE)))
    private val notFound = CommandExecutionException(listOf("ps"), IOException("No such file"))

    @Test
    fun `a failed scan with nothing reported gives no agents to show`() {
        assertNull(AgentDetection.of(emptyMap(), notFound).reported)
        assertEquals(idle, AgentDetection.of(idle, notFound).reported)
        assertEquals(emptyMap(), AgentDetection.NONE.reported)
    }

    @Test
    fun `only agents at work keep a worktree in use`() {
        assertEquals(setOf("/projects/TASK-2"), AgentDetection.of(idle + workingIn("/projects/TASK-2").agents).worktreesInUse)
    }

    @Test
    fun `only a scan that ran out of time leaves the agents unchecked`() {
        assertEquals(scanOutOfTime.scanFailure?.message, scanOutOfTime.unchecked?.detail)
        assertNull(AgentDetection.of(idle, notFound).unchecked)
        assertNull(AgentDetection.NONE.unchecked)
    }
}
