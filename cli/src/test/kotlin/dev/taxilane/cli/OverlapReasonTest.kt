package dev.taxilane.cli

import dev.taxilane.domain.model.MergeForecast
import dev.taxilane.domain.model.OverlapPair
import dev.taxilane.domain.model.OverlapWorktree
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Path
import kotlin.io.path.readLines
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class OverlapReasonTest {

    private val expected = mapOf(
        MergeForecast.GitTooOld("2.38") to ("git-too-old" to "2.38"),
        MergeForecast.MergeDriver("union") to ("merge-driver" to "union"),
        MergeForecast.MovedOnOneSide to ("moved-or-deleted" to null),
        MergeForecast.Failed("fatal: bad object") to ("check-failed" to "fatal: bad object"),
    )

    private fun reasonAndDetail(merge: MergeForecast): Pair<String?, String?> {
        val pair = pairJson(OverlapPair(OverlapWorktree("/wt/TASK-1", null, "develop"), OverlapWorktree("/wt/TASK-2", null, "develop"), merge))
        return pair.getValue("reason").jsonPrimitive.contentOrNull to pair.getValue("detail").jsonPrimitive.contentOrNull
    }

    @Test
    fun `every reason a merge can't be told has its own label and detail`() {
        assertEquals(MergeForecast.Unknown::class.java.permittedSubclasses.toSet(), expected.keys.map { it.javaClass }.toSet())
        assertEquals(expected, expected.keys.associateWith(::reasonAndDetail))

        val labels = expected.values.map { it.first }
        assertEquals(labels.distinct(), labels)
        assertEquals(emptyList(), labels.filterNot(Regex("[a-z]+(-[a-z]+)*")::matches))
    }

    @Test
    fun `a merge that can be told has neither reason nor detail`() {
        assertEquals(null to null, reasonAndDetail(MergeForecast.Clean))
        assertEquals(null to null, reasonAndDetail(MergeForecast.Conflict))
    }

    @Test
    fun `both guides name every label`() {
        listOf("docs/guide/cli.md", "docs/guide/cli.es.md").forEach { guide ->
            val lines = Path.of("").toAbsolutePath().parent.resolve(guide).readLines()
            val json = lines.dropWhile { it != "### `overlap`" }.first { it.startsWith("- `--json`") }

            expected.values.forEach { (label, _) -> assertContains(json, "`$label`", message = "the --json of overlap in $guide") }
        }
    }
}
