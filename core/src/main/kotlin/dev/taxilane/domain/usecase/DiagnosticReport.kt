package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.DiagnosticsLog
import dev.taxilane.domain.model.DiagnosticEntry
import dev.taxilane.domain.model.InstallationFinding
import dev.taxilane.domain.model.InstallationReport
import dev.taxilane.domain.model.Redactor
import kotlinx.coroutines.CancellationException

class DiagnosticReport(
    private val version: String,
    private val log: DiagnosticsLog,
    private val systemProperty: (String) -> String? = System::getProperty,
    private val installation: (suspend () -> InstallationReport)? = null,
    private val redact: (String) -> String = { it },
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
                lines.forEach { appendLine(redact(it)) }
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
        InstallationReportText.lines(report).map { line -> hideFolders(line, pluginFolders(report)) }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        listOf("The installation check couldn't run: ${error.message ?: error::class.simpleName}")
    }

    private fun pluginFolders(report: InstallationReport): List<String> =
        report.checks.map { it.finding }.filterIsInstance<InstallationFinding.HerdrPluginCheck>().mapNotNull { it.status.plugin?.root }

    private fun hideFolders(line: String, folders: List<String>): String =
        folders.fold(line) { hidden, folder -> hidden.replace(folder, Redactor.PATH_PLACEHOLDER) }

    private fun property(name: String): String = systemProperty(name).orEmpty().ifBlank { "unknown" }

    private fun format(entry: DiagnosticEntry): String =
        "${entry.timestamp} [${entry.kind}] ${entry.message}" + entry.stackTrace?.let { "\n$it" }.orEmpty()

    private companion object {
        const val ENTRY_LIMIT = 50
    }
}
