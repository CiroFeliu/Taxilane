package dev.taxilane.architecture

import java.nio.file.Path
import kotlin.io.path.readLines
import kotlin.test.Test
import kotlin.test.assertEquals

class HeadlessCommandLineTest {

    private val entryPoint = Path.of("").toAbsolutePath().parent.resolve("cli/src/main/kotlin/dev/taxilane/cli/Main.kt")

    @Test
    fun `the command line goes headless before anything else, so it never shows as an app`() {
        val lines = entryPoint.readLines().map { it.trim() }
        val start = lines.indexOfFirst { it.startsWith("fun runTaxilane(") }

        assertEquals("System.setProperty(\"java.awt.headless\", \"true\")", lines[start + 1])
    }
}
