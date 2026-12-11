package dev.taxilane.infrastructure

import dev.taxilane.domain.model.DaemonState
import dev.taxilane.domain.model.GradleClient
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GradleDaemonHoldsTest {

    private val mcpClient = GradleClient(11, listOf("-q", ":desktopApp:hotMcpServer"))

    @Test
    fun `the listening port is read from lsof's name field`() {
        assertEquals(17898, parseListeningPort("p62060\nf12\nn127.0.0.1:17898\n"))
        assertNull(parseListeningPort(""))
        assertNull(parseListeningPort("nlocalhost:http\n"))
    }

    @Test
    fun `a busy daemon whose client asked for a task that never ends is held`() {
        assertEquals(DaemonState.Held(sessionEnded = false), heldOrRecorded(DaemonState.Busy, mcpClient))
        assertEquals(DaemonState.Held(sessionEnded = true), heldOrRecorded(DaemonState.Busy, mcpClient.copy(orphaned = true)))
    }

    @Test
    fun `any other daemon keeps its recorded state`() {
        val idle = DaemonState.Idle(Instant.EPOCH)
        assertEquals(DaemonState.Busy, heldOrRecorded(DaemonState.Busy, null))
        assertEquals(DaemonState.Busy, heldOrRecorded(DaemonState.Busy, GradleClient(11, listOf("build"))))
        assertEquals(idle, heldOrRecorded(idle, mcpClient))
    }
}
