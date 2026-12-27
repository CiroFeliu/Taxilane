package dev.taxilane.e2e

import dev.taxilane.AppContainer
import dev.taxilane.smoke.SMOKE_TEST_LOCAL_FILES_VARIABLE
import dev.taxilane.smoke.SmokeTestScenario
import dev.taxilane.smoke.runSmokeTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SmokeTestE2eTest {

    @Test
    fun `the packaged app's smoke test creates a worktree with its local files and reports it`() {
        val environment = E2eEnvironment.prepare()
        environment.installFakeTaxilane()
        val repository = environment.repository("sample-app", ignored = mapOf(".env.local" to "API_URL=http://localhost\n"))
        val report = File(environment.workspace, "reports/smoke.json")
        val variables = mapOf(SmokeTestScenario.REPOSITORY_VARIABLE to repository.path, SMOKE_TEST_LOCAL_FILES_VARIABLE to ".env.local")

        val status = runSmokeTest(report.path, variables::get) { AppContainer(environment.hostEnvironment()) }

        assertEquals(0, status, report.readText())
        assertTrue(report.readText().contains(SmokeTestScenario.WORKTREE_TASK_ID))
    }

    @Test
    fun `an app that can't be put together fails with its error`() {
        val environment = E2eEnvironment.prepare()
        val report = File(environment.workspace, "smoke.json")

        val status = runSmokeTest(report.path, { null }) { error("no home") }

        assertEquals(1, status)
        assertTrue(report.readText().contains("no home"))
    }
}
