package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.ProjectConfig
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HasDeviceBesideSimulatorUseCaseTest {

    private val config = ProjectConfig("~/projects/main-repo", "~/projects/worktrees", emptyList())

    private suspend fun beside(emulator: () -> String?, phone: () -> String?): Boolean =
        HasDeviceBesideSimulatorUseCase({ _, _ -> emulator() }, { phone() })(config, "~/projects/worktrees/TASK-123")

    @Test
    fun `a running emulator or a held physical device is beside the simulator`() = runTest {
        assertTrue(beside({ "emulator-5556" }, { null }))
        assertTrue(beside({ null }, { "R5CT10ABCDE" }))
        assertFalse(beside({ null }, { null }))
    }

    @Test
    fun `a lookup that fails doesn't hide what the other one finds`() = runTest {
        assertTrue(beside({ error("adb") }, { "R5CT10ABCDE" }))
        assertFalse(beside({ null }, { error("adb") }))
    }
}
