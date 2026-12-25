package dev.taxilane.cli

import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.RunnerOpening
import dev.taxilane.domain.model.RunnerOutcome
import kotlin.test.Test
import kotlin.test.assertEquals

class RunnerOpeningLinesTest {

    private fun line(runner: RunnerId, outcome: RunnerOutcome): String =
        openingLine("~/projects/TASK-123", RunnerOpening(runner, outcome, "t1", "claude", null))

    @Test
    fun `only Herdr tells a live agent left in the background from a focused one`() {
        val differing = RunnerId.entries.filter { line(it, RunnerOutcome.ALREADY_OPEN) != line(it, RunnerOutcome.FOCUSED) }

        assertEquals(listOf(RunnerId.HERDR), differing)
        assertEquals("~/projects/TASK-123 is already open in Herdr with its agent running (pane t1)", line(RunnerId.HERDR, RunnerOutcome.ALREADY_OPEN))
    }
}
