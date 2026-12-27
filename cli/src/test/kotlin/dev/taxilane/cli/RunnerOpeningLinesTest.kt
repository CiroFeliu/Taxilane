package dev.taxilane.cli

import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.RunnerOpening
import dev.taxilane.domain.model.RunnerOutcome
import dev.taxilane.domain.model.printable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RunnerOpeningLinesTest {

    private fun line(runner: RunnerId, outcome: RunnerOutcome): String =
        openingLine("~/projects/TASK-123", RunnerOpening(runner, outcome, "t1", "claude", null))

    @Test
    fun `every runner tells a live agent left in the background from a focused one`() {
        assertEquals("~/projects/TASK-123 is already open in Herdr with its agent running (pane t1)", line(RunnerId.HERDR, RunnerOutcome.ALREADY_OPEN))
        assertEquals("~/projects/TASK-123 is already open in Orca with its agent running (terminal t1)", line(RunnerId.ORCA, RunnerOutcome.ALREADY_OPEN))
        assertEquals("~/projects/TASK-123 is already open in the Herdr app with its agent running (terminal t1)", line(RunnerId.HERDR_APP, RunnerOutcome.ALREADY_OPEN))
        RunnerId.entries.forEach { assertNotEquals(line(it, RunnerOutcome.FOCUSED), line(it, RunnerOutcome.ALREADY_OPEN)) }
    }

    @Test
    fun `Orca says opened whether or not it had the worktree`() {
        assertEquals(line(RunnerId.ORCA, RunnerOutcome.STARTED_AGENT), line(RunnerId.ORCA, RunnerOutcome.OPENED))
    }

    @Test
    fun `skipped devices have a line with the path escaped and shown ones have none`() {
        val opening = RunnerOpening(RunnerId.ORCA, RunnerOutcome.OPENED, "t1", "claude")
        val hidden = "~/projects/TASK\u200B-123"

        assertNull(skippedDevicesLine(hidden, opening))
        val line = skippedDevicesLine(hidden, opening.copy(devicesSkipped = true)).orEmpty()
        assertTrue(line.startsWith("taxilane: didn't show ${printable(hidden)}'s devices in Orca: "), line)
        assertFalse("\u200B" in line, line)
    }
}
