package dev.taxilane.ui.machine

import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals

class SimulatorStorageResourcesTest {

    private val scope = TestScope()
    private val supported = MachineSimulatorStorage(
        scope,
        SimulatorStorageActions(
            supported = true,
            list = { Result.failure(IllegalStateException("unused")) },
            deleteRuntime = { Result.failure(IllegalStateException("unused")) },
            deleteUnavailable = { Result.failure(IllegalStateException("unused")) },
        ),
    )
    private val unsupported = MachineSimulatorStorage(scope, SimulatorStorageActions.NONE)

    @Test
    fun `the simulators show with Xcode's derived data where simulator storage is supported`() {
        val xcode = setOf(MachineResource.XCODE_DERIVED_DATA)

        assertEquals(xcode + MachineResource.IOS_SIMULATORS, xcode.withSimulatorStorage(supported))
        assertEquals(xcode, xcode.withSimulatorStorage(unsupported))
        assertEquals(emptySet(), emptySet<MachineResource>().withSimulatorStorage(supported))
    }
}
