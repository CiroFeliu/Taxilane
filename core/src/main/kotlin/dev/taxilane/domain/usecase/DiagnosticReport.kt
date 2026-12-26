package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.DiagnosticsLog
import dev.taxilane.domain.model.DiagnosticEntry
import dev.taxilane.domain.model.InstallationFinding
import dev.taxilane.domain.model.InstallationReport
import kotlinx.coroutines.CancellationException

class DiagnosticReport(
    private val version: String,
    private val log: DiagnosticsLog,
    private val systemProperty: (String) -> String? = System::getProperty,
    private val installation: (suspend () -> InstallationReport)? = null,
    private val redact: (String, Collection<String>) -> String = { text, _ -> text },
) {
    suspend fun build(): String {
        val installationLines = installation?.let { installationLines(it) }
        val entries = log.recent(ENTRY_LIMIT)
        return buildString {
            appendLine("Taxilane diagnostic report")
            appendLine("Version: $version")
            appendLine("Operating system: ${property("os.name")} ${property("os.version")}")
            appendLine("Architecture: ${property("os.arch")}")
            appendLine("Java runtime: ${property("java.runtime.version")}")
            appendLine()
            installationLines?.let { lines ->
                appendLine("Installation:")
                lines.forEach { appendLine(it) }
                appendLine()
            }
            if (entries.isEmpty()) {
                append("No errors were recorded.")
            } else {
                appendLine("Recent entries (${entries.size}):")
                entries.forEach { appendLine(format(it)) }
            }
        }.trimEnd()
    }

    private suspend fun installationLines(check: suspend () -> InstallationReport): List<String> = try {
        val report = check()
        val paths = report.checks.flatMap { it.finding.paths() }
        InstallationReportText.lines(withoutMultirepoNames(report)).map { redact(it, paths) }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        listOf(redact("The installation check couldn't run: ${error.message ?: error::class.simpleName}", emptyList()))
    }

    private fun withoutMultirepoNames(report: InstallationReport): InstallationReport = InstallationReport(
        report.checks.map { check ->
            val finding = check.finding
            if (finding is InstallationFinding.MultirepoCheck) check.copy(finding = finding.copy(name = MULTIREPO_PLACEHOLDER)) else check
        },
    )

    private fun property(name: String): String = systemProperty(name).orEmpty().ifBlank { "unknown" }

    private fun format(entry: DiagnosticEntry): String =
        "${entry.timestamp} [${entry.kind}] ${entry.message}" + entry.stackTrace?.let { "\n$it" }.orEmpty()

    private companion object {
        const val ENTRY_LIMIT = 50
        const val MULTIREPO_PLACEHOLDER = "<multirepo>"
    }
}
