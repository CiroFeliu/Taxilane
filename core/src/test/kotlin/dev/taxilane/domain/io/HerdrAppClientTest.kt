package dev.taxilane.domain.io

import dev.taxilane.domain.model.AgentLaunchLine
import dev.taxilane.domain.model.HerdrAppError
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

class HerdrAppClientTest {

    private val none = HerdrAppClient.NONE

    @Test
    fun `no Herdr app is installed, running or listing anything`() = runTest {
        assertFalse(none.isInstalled())
        assertNull(none.location())
        assertFalse(none.coreRunning())
        assertFalse(none.windowRunning())
        assertEquals(emptyList(), none.terminals())
        assertEquals(emptyList(), none.spaces())
    }

    @Test
    fun `every action of no Herdr app fails as not installed`() = runTest {
        assertFailsWith<HerdrAppError.NotInstalled> { none.startWindow() }
        assertFailsWith<HerdrAppError.NotInstalled> { none.newSpace("x", "/a", emptyList(), AgentLaunchLine.plain("claude"), focus = true) }
        assertFailsWith<HerdrAppError.NotInstalled> { none.newTab("sp", "/a", emptyList(), AgentLaunchLine.plain("claude"), focus = true) }
        assertFailsWith<HerdrAppError.NotInstalled> { none.focusAgent("t1") }
        assertFailsWith<HerdrAppError.NotInstalled> { none.closeSpace("sp") }
        assertFailsWith<HerdrAppError.NotInstalled> { none.killTerminal("t1") }
    }
}
