package dev.taxilane.infrastructure

import dev.taxilane.domain.io.BackgroundCommandLauncher
import dev.taxilane.domain.io.DiagnosticsLog
import dev.taxilane.domain.model.DiagnosticEntry
import dev.taxilane.domain.model.DiagnosticKind
import dev.taxilane.domain.model.HostOs
import java.io.File
import java.io.IOException
import java.time.Instant

data class OwnProcess(val appLauncher: String?, val javaHome: String, val classPath: String, val mainClass: String = TAXILANE_MAIN_CLASS) {
    companion object {
        private const val TAXILANE_MAIN_CLASS = "dev.taxilane.cli.MainKt"

        fun current() = OwnProcess(System.getProperty("jpackage.app-path"), System.getProperty("java.home"), System.getProperty("java.class.path"))
    }
}

class SelfCommandLauncher(
    private val os: HostOs,
    private val process: OwnProcess,
    private val diagnostics: () -> DiagnosticsLog,
    private val now: () -> Instant = Instant::now,
) : BackgroundCommandLauncher {

    override fun startInBackground(arguments: List<String>) {
        try {
            ProcessBuilder(command(arguments))
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start()
                .outputStream.close()
        } catch (error: IOException) {
            val name = arguments.take(COMMAND_NAME_LENGTH).joinToString(" ")
            diagnostics().record(DiagnosticEntry(now(), DiagnosticKind.BACKGROUND_TASK, "Couldn't start 'taxilane $name' in the background: ${error.message}"))
        }
    }

    fun command(arguments: List<String>): List<String> = executable() + arguments

    private fun executable(): List<String> {
        if (process.appLauncher != null) return listOf(process.appLauncher)
        val java = File(File(process.javaHome, "bin"), if (os.isWindows) "java.exe" else "java").path
        return listOf(java, "-cp", process.classPath, process.mainClass)
    }

    private companion object {
        const val COMMAND_NAME_LENGTH = 2
    }
}
