package dev.taxilane.architecture

import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class RatchetTest {

    @Test
    fun `caps and baselines are never loosened against the base branch`() {
        val ref = System.getenv("RATCHET_BASE_REF")?.takeIf { it.isNotBlank() }
        if (ref == null) {
            println("RATCHET_BASE_REF is not set: there is no base branch to compare caps and baselines with")
            return
        }
        assertEquals(emptyList(), RatchetBase(Path.of("").toAbsolutePath().parent, ref).loosened())
    }
}
