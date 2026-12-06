package dev.taxilane.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals

class RunnerTest {

    @Test
    fun `nothing chosen with both installed uses Herdr`() {
        assertEquals(RunnerId.HERDR, runnerInUse(null) { true })
    }

    @Test
    fun `nothing chosen with only Orca installed uses Orca`() {
        assertEquals(RunnerId.ORCA, runnerInUse(null) { it == RunnerId.ORCA })
    }

    @Test
    fun `the chosen runner is used when it's installed`() {
        assertEquals(RunnerId.ORCA, runnerInUse(RunnerId.ORCA) { true })
    }

    @Test
    fun `an uninstalled choice falls back to the installed runner`() {
        assertEquals(RunnerId.HERDR, runnerInUse(RunnerId.ORCA) { it == RunnerId.HERDR })
    }

    @Test
    fun `with nothing installed the choice is kept, and Herdr without one`() {
        assertEquals(RunnerId.ORCA, runnerInUse(RunnerId.ORCA) { false })
        assertEquals(RunnerId.HERDR, runnerInUse(null) { false })
    }

    @Test
    fun `the runner in use comes first`() {
        assertEquals(listOf(RunnerId.ORCA, RunnerId.HERDR, RunnerId.HERDR_APP), runnersInUseOrder(RunnerId.ORCA))
        assertEquals(listOf(RunnerId.HERDR, RunnerId.ORCA, RunnerId.HERDR_APP), runnersInUseOrder(RunnerId.HERDR))
        assertEquals(listOf(RunnerId.HERDR_APP, RunnerId.HERDR, RunnerId.ORCA), runnersInUseOrder(RunnerId.HERDR_APP))
    }

    @Test
    fun `nothing chosen with only the Herdr app installed uses the Herdr app`() {
        assertEquals(RunnerId.HERDR_APP, runnerInUse(null) { it == RunnerId.HERDR_APP })
    }

    @Test
    fun `the Herdr app comes after Herdr and Orca when nothing is chosen`() {
        assertEquals(RunnerId.ORCA, runnerInUse(null) { it != RunnerId.HERDR })
    }

    @Test
    fun `flags are kebab case and JSON keys keep the enum name`() {
        assertEquals(listOf("herdr", "orca", "herdr-app"), RunnerId.entries.map { it.flag })
        assertEquals(listOf("herdr", "orca", "herdr_app"), RunnerId.entries.map { it.jsonKey })
    }
}
