package dev.taxilane.smoke

import dev.taxilane.AppContainer
import dev.taxilane.domain.model.BranchType
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Paths

const val SMOKE_TEST_REPORT_VARIABLE = "TAXILANE_SMOKE_TEST_REPORT"
const val SMOKE_TEST_LOCAL_FILES_VARIABLE = "TAXILANE_SMOKE_TEST_LOCAL_FILES"

fun smokeTestReportPath(arguments: List<String>, variable: (String) -> String?): String? =
    variable(SMOKE_TEST_REPORT_VARIABLE)?.takeIf { arguments.isEmpty() && it.isNotBlank() }

fun smokeTestLocalFiles(variable: (String) -> String?): List<String> =
    variable(SMOKE_TEST_LOCAL_FILES_VARIABLE).orEmpty().split(',').map(String::trim).filter(String::isNotEmpty)

fun runSmokeTest(reportPath: String, variable: (String) -> String?, createContainer: () -> AppContainer): Int {
    val report = runCatching {
        runBlocking { smokeTestScenario(createContainer()).run(variable(SmokeTestScenario.REPOSITORY_VARIABLE), smokeTestLocalFiles(variable)) }
    }.getOrElse { error ->
        SmokeTestReport(listOf(SmokeStep(SmokeStepName.SCENARIO, SmokeStepStatus.FAILED, error.stackTraceToString())))
    }
    writeSmokeTestReport(reportPath, report)
    return report.exitStatus
}

fun writeSmokeTestReport(reportPath: String, report: SmokeTestReport) = writeSmokeTestFile(reportPath, report.toJson())

internal fun writeSmokeTestFile(reportPath: String, content: String) {
    val path = Paths.get(reportPath).toAbsolutePath()
    Files.createDirectories(path.parent)
    Files.writeString(path, content)
}

private fun smokeTestScenario(container: AppContainer) = SmokeTestScenario(
    hooks = container.claudeHooks,
    tour = container.tour,
    projectForm = { container.projectConfigViewModel(existingProject = null) },
    declaredCopies = { repository -> container.repositoryProvisioningSource.read(repository).copyPatterns },
    createWorktree = { config, taskId -> container.worktreeUseCases(config).create(taskId, BranchType.FEATURE) },
)
