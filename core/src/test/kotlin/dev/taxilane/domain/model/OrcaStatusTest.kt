package dev.taxilane.domain.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OrcaStatusTest {

    @Test
    fun `Orca leaves a replaced simulator booted from 1_4_305`() {
        assertTrue(OrcaStatus(running = true, version = "1.4.305").keepsReplacedSimulator)
        assertTrue(OrcaStatus(running = true, version = "1.4.324").keepsReplacedSimulator)
        assertTrue(OrcaStatus(running = true, version = "2.0.0").keepsReplacedSimulator)
    }

    @Test
    fun `an older Orca shuts a replaced simulator down`() {
        assertFalse(OrcaStatus(running = true, version = "1.4.304").keepsReplacedSimulator)
        assertFalse(OrcaStatus(running = true, version = "1.4.243").keepsReplacedSimulator)
    }

    @Test
    fun `an Orca whose version isn't known counts as older`() {
        assertFalse(OrcaStatus(running = true).keepsReplacedSimulator)
    }
}
