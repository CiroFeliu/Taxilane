package dev.taxilane

import dev.taxilane.smoke.smokeTestReportPath

internal class StartActions(
    private val commandLine: (List<String>) -> Int,
    private val smokeTest: (reportPath: String) -> Int,
    private val prepareUserFolder: () -> Boolean,
    private val openWindow: () -> Unit,
    private val exit: (Int) -> Unit,
) {
    fun start(arguments: List<String>, variable: (String) -> String?) {
        val cliArguments = arguments.filterNot { it.startsWith("-psn_") }
        val report = if (cliArguments.isEmpty()) smokeTestReportPath(cliArguments, variable) else null
        val status = when {
            cliArguments.isNotEmpty() -> commandLine(cliArguments)
            report != null -> smokeTest(report)
            !prepareUserFolder() -> 1
            else -> null
        }
        if (status != null) return exit(status)
        configureMacApplication()
        openWindow()
    }
}
