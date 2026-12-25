package dev.taxilane.ui.machine

import dev.taxilane.domain.model.BuildSize
import dev.taxilane.domain.model.BuildSlot
import dev.taxilane.domain.model.BuildTurnState
import dev.taxilane.domain.model.ProcessIdentity
import dev.taxilane.domain.model.SlotAmount
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class BuildTurnWatchTest {

    private var result: Result<BuildTurnState> = Result.success(BuildTurnState(limit = 2, running = emptyList(), waiting = emptyList()))
    private val watch = BuildTurnWatch { result }

    @Test
    fun `nothing is known before the first read`() {
        assertNull(watch.state)
        assertNull(watch.summary)
        assertFalse(watch.isActive)
    }

    @Test
    fun `a failed read keeps the last state and can be dismissed`() = runTest {
        watch.refresh()
        result = Result.failure(IllegalStateException("unreadable"))

        watch.refresh()

        assertEquals(MachineSummary(0, poolInUse = 0, poolLimit = 2, slotsInUse = SlotAmount(0)), watch.summary)
        assertEquals("unreadable", watch.failure?.message)
        watch.dismissFailure()
        assertNull(watch.failure)
    }

    @Test
    fun `small builds take half a slot`() = runTest {
        val small = BuildSlot("a", "/a/.git", "/a", "./gradlew", 0L, ProcessIdentity(1, 1), BuildSize.SMALL)
        result = Result.success(BuildTurnState(limit = 1, running = listOf(small, small.copy(id = "b")), waiting = emptyList()))

        watch.refresh()

        assertEquals(MachineSummary(0, poolInUse = 2, poolLimit = 1, slotsInUse = SlotAmount(2)), watch.summary)
    }

    @Test
    fun `a successful read clears the failure`() = runTest {
        result = Result.failure(IllegalStateException("unreadable"))
        watch.refresh()
        result = Result.success(BuildTurnState.EMPTY)

        watch.refresh()

        assertNull(watch.failure)
        assertEquals(BuildTurnState.EMPTY, watch.state)
    }
}
