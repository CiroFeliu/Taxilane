package dev.taxilane.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals

class CommandLineToolStateTest {

    @Test
    fun `only a command whose app is gone or that is incomplete needs repair`() {
        assertEquals(
            listOf(CommandLineToolState.BROKEN, CommandLineToolState.INCOMPLETE),
            CommandLineToolState.entries.filter { it.needsRepair },
        )
    }
}
