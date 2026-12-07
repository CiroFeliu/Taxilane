package dev.taxilane.architecture

import java.nio.file.Path
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertEquals

class RatchetTest {

    private val root: Path = Path.of("").toAbsolutePath().parent
    private val exceptionsPath = "core/src/test/kotlin/dev/taxilane/architecture/ArchitectureExceptions.kt"

    private fun atBase(ref: String, path: String): String? {
        val process = ProcessBuilder("git", "show", "$ref:$path").directory(root.toFile()).redirectErrorStream(false).start()
        val text = process.inputStream.bufferedReader().readText()
        process.errorStream.readAllBytes()
        return text.takeIf { process.waitFor() == 0 }
    }

    private fun baselines(): List<String> = SourceTree.MODULES.flatMap { module ->
        root.resolve(module).listDirectoryEntries("detekt-baseline-*.xml").filter { it.isRegularFile() }.map { "$module/${it.name}" }
    }.sorted()

    @Test
    fun `caps and baselines are never loosened against the base branch`() {
        val ref = System.getenv("RATCHET_BASE_REF")?.takeIf { it.isNotBlank() }
        if (ref == null) {
            println("RATCHET_BASE_REF is not set: there is no base branch to compare caps and baselines with")
            return
        }
        val baseExceptions = requireNotNull(atBase(ref, exceptionsPath)) { "Could not read $exceptionsPath at $ref" }
        val headExceptions = root.resolve(exceptionsPath).readText()
        val caps = Ratchet.loosenedCaps(Ratchet.caps(baseExceptions), Ratchet.caps(headExceptions)) +
            Ratchet.loosenedCounts(Ratchet.counts(baseExceptions), Ratchet.counts(headExceptions))
        val entries = Ratchet.addedBaselineEntries(baselines().map { Ratchet.Baseline(it, atBase(ref, it), root.resolve(it).readText()) })
        assertEquals(emptyList(), caps + entries)
    }
}
