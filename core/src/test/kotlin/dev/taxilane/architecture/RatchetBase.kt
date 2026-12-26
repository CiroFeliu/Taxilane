package dev.taxilane.architecture

import java.nio.file.Path
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText

class RatchetBase(private val root: Path, private val ref: String) {

    private data class GitResult(val exitCode: Int, val output: String)

    fun loosened(): List<String> = mergeBases().flatMap { loosenedSince(it) }.distinct()

    private fun mergeBases(): List<String> {
        check(git("rev-parse", "--is-shallow-repository").output.trim() == "false") {
            "Can't compare with $ref: the merge-base needs the full history, and this isn't a full clone"
        }
        check(git("rev-parse", "--verify", "--quiet", "$ref^{commit}").exitCode == 0) {
            "Can't compare with $ref: it is not a known commit, fetch it first"
        }
        val commits = mergeBasesWith("HEAD")
        check(commits.isNotEmpty()) { "Can't compare with $ref: HEAD and $ref have no merge-base" }
        return (commits + mergeBasesWith("MERGE_HEAD")).distinct()
    }

    private fun mergeBasesWith(commit: String): List<String> =
        git("merge-base", "--all", ref, commit).output.lines().filter { it.isNotBlank() }

    private fun loosenedSince(commit: String): List<String> {
        val baseExceptions = requireNotNull(fileAt(commit, EXCEPTIONS_PATH)) { "Could not read $EXCEPTIONS_PATH at $commit" }
        val headExceptions = root.resolve(EXCEPTIONS_PATH).readText()
        val caps = Ratchet.loosenedCaps(Ratchet.caps(baseExceptions), Ratchet.caps(headExceptions))
        val counts = Ratchet.loosenedCounts(Ratchet.counts(baseExceptions), Ratchet.counts(headExceptions))
        val baselines = baselines().map { Ratchet.Baseline(it, fileAt(commit, it), root.resolve(it).readText()) }
        return caps + counts + Ratchet.addedBaselineEntries(baselines)
    }

    private fun baselines(): List<String> = SourceTree.MODULES.flatMap { module ->
        root.resolve(module).listDirectoryEntries("detekt-baseline-*.xml").filter { it.isRegularFile() }.map { "$module/${it.name}" }
    }.sorted()

    private fun fileAt(commit: String, path: String): String? = git("show", "$commit:$path").takeIf { it.exitCode == 0 }?.output

    private fun git(vararg args: String): GitResult {
        val process = ProcessBuilder("git", *args).directory(root.toFile()).redirectError(ProcessBuilder.Redirect.DISCARD).start()
        val output = process.inputStream.bufferedReader().readText()
        return GitResult(process.waitFor(), output)
    }

    companion object {
        const val EXCEPTIONS_PATH = "core/src/test/kotlin/dev/taxilane/architecture/ArchitectureExceptions.kt"
    }
}
