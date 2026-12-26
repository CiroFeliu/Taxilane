package dev.taxilane.architecture

import kotlin.test.Test
import kotlin.test.assertEquals

class RatchetRulesTest {

    private fun exceptions(vararg entries: String): String =
        "val ARGV_EXCEPTIONS: Set<String> = setOf(\n    core(\"Other.kt\"),\n)\n\n" +
            "val FILE_LENGTH_CAPS: Map<String, Int> = mapOf(\n" + entries.joinToString("") { "    $it,\n" } + ")\n\n" +
            "val OTHER: Map<String, Int> = mapOf(\n    cli(\"Ignored.kt\") to 1,\n)\n"

    private fun baseline(vararg ids: String): String =
        "<SmellBaseline>\n  <CurrentIssues>\n" + ids.joinToString("") { "    <ID>$it</ID>\n" } + "  </CurrentIssues>\n</SmellBaseline>\n"

    @Test
    fun `caps are read only from the file length caps`() {
        assertEquals(
            mapOf("cli(\"Big.kt\")" to 900, "desktop(\"ui/Board.kt\")" to 1275),
            Ratchet.caps(exceptions("cli(\"Big.kt\") to 900", "desktop(\"ui/Board.kt\") to 1275")),
        )
    }

    @Test
    fun `a raised or added cap is reported, and a lowered or removed one is not`() {
        val base = mapOf("cli(\"Big.kt\")" to 900, "cli(\"Lowered.kt\")" to 600, "cli(\"Removed.kt\")" to 500)
        val head = mapOf("cli(\"Big.kt\")" to 910, "cli(\"Lowered.kt\")" to 590, "cli(\"New.kt\")" to 450)
        assertEquals(
            listOf(
                "cli(\"Big.kt\"): cap raised from 900 to 910; caps are never raised",
                "cli(\"New.kt\"): added to the file length caps with 450; files are never added to the caps",
            ),
            Ratchet.loosenedCaps(base, head),
        )
    }

    @Test
    fun `new baseline entries are reported, and removed ones are not`() {
        assertEquals(
            listOf("core/detekt-baseline-main.xml: new baseline entry LongMethod:A.kt:A\$fun a; baselines are never regenerated to add findings"),
            Ratchet.addedBaselineEntries(
                "core/detekt-baseline-main.xml",
                baseline("ReturnCount:B.kt:B\$fun b", "LargeClass:C.kt:C"),
                baseline("ReturnCount:B.kt:B\$fun b", "LongMethod:A.kt:A\$fun a"),
            ),
        )
    }

    @Test
    fun `a baseline missing in the base counts every entry as new`() {
        assertEquals(1, Ratchet.addedBaselineEntries("cli/detekt-baseline-e2eTest.xml", null, baseline("LongMethod:A.kt:A\$fun a")).size)
    }

    @Test
    fun `baselines are adopted when the base has none`() {
        val head = baseline("LongMethod:A.kt:A\$fun a")
        assertEquals(emptyList(), Ratchet.addedBaselineEntries(listOf(Ratchet.Baseline("core/detekt-baseline-main.xml", null, head))))
        assertEquals(
            1,
            Ratchet.addedBaselineEntries(
                listOf(Ratchet.Baseline("core/detekt-baseline-main.xml", head, head), Ratchet.Baseline("cli/detekt-baseline-main.xml", null, head)),
            ).size,
        )
    }

    @Test
    fun `use case default counts and the legacy fake cap never grow`() {
        val base = "val USE_CASE_DEFAULT_EXCEPTIONS: Map<String, Int> = mapOf(\n    \"AUseCase\" to 2,\n    \"BUseCase\" to 1,\n)\n\nconst val LEGACY_FILE_MANAGER_FAKE_USERS = 99\n"
        val head = "val USE_CASE_DEFAULT_EXCEPTIONS: Map<String, Int> = mapOf(\n    \"AUseCase\" to 3,\n    \"CUseCase\" to 1,\n)\n\nconst val LEGACY_FILE_MANAGER_FAKE_USERS = 100\n"
        assertEquals(
            listOf(
                "USE_CASE_DEFAULT_EXCEPTIONS[AUseCase]: raised from 2 to 3; exception counts never grow",
                "USE_CASE_DEFAULT_EXCEPTIONS[CUseCase]: added with 1; exception counts never grow",
                "LEGACY_FILE_MANAGER_FAKE_USERS: raised from 99 to 100; exception counts never grow",
            ),
            Ratchet.loosenedCounts(Ratchet.counts(base), Ratchet.counts(head)),
        )
        assertEquals(emptyList(), Ratchet.loosenedCounts(Ratchet.counts(head), Ratchet.counts(base)).filter { "raised" in it })
    }

    @Test
    fun `engine default counts never grow and are adopted when missing in the base`() {
        val useCases = "val USE_CASE_DEFAULT_EXCEPTIONS: Map<String, Int> = mapOf(\n    \"AUseCase\" to 2,\n)\n"
        fun text(vararg entries: String) = "$useCases\nval ENGINE_DEFAULT_EXCEPTIONS: Map<String, Int> = mapOf(\n${entries.joinToString("\n") { "    $it," }}\n)\n"
        val base = text("\"HerdrAppAgentLauncher\" to 3", "\"EngineOptions\" to 4")
        val head = text("\"HerdrAppAgentLauncher\" to 4", "\"EngineOptions\" to 3", "\"ZellijAgentRunner\" to 1")

        assertEquals(
            listOf(
                "ENGINE_DEFAULT_EXCEPTIONS[HerdrAppAgentLauncher]: raised from 3 to 4; exception counts never grow",
                "ENGINE_DEFAULT_EXCEPTIONS[ZellijAgentRunner]: added with 1; exception counts never grow",
            ),
            Ratchet.loosenedCounts(Ratchet.counts(base), Ratchet.counts(head)),
        )
        assertEquals(emptyList(), Ratchet.loosenedCounts(Ratchet.counts(useCases), Ratchet.counts(head)))
    }

    @Test
    fun `discarded failure counts never grow`() {
        fun text(vararg entries: String) = "val DISCARDED_FAILURE_EXCEPTIONS: Map<String, Int> = mapOf(\n${entries.joinToString("\n") { "    $it," }}\n)\n"
        val base = text("domain(\"usecase/A.kt\") to 1", "domain(\"usecase/B.kt\") to 2")
        val head = text("domain(\"usecase/A.kt\") to 2", "domain(\"usecase/B.kt\") to 1", "domain(\"usecase/C.kt\") to 1")

        assertEquals(
            listOf(
                "DISCARDED_FAILURE_EXCEPTIONS[usecase/A.kt]: raised from 1 to 2; exception counts never grow",
                "DISCARDED_FAILURE_EXCEPTIONS[usecase/C.kt]: added with 1; exception counts never grow",
            ),
            Ratchet.loosenedCounts(Ratchet.counts(base), Ratchet.counts(head)),
        )
    }

    @Test
    fun `count lists missing in the base are adopted`() {
        val head = "val USE_CASE_DEFAULT_EXCEPTIONS: Map<String, Int> = mapOf(\n    \"AUseCase\" to 3,\n)\n\nconst val LEGACY_FILE_MANAGER_FAKE_USERS = 100\n"
        assertEquals(emptyList(), Ratchet.loosenedCounts(Ratchet.counts("val FILE_LENGTH_CAPS = mapOf(\n)\n"), Ratchet.counts(head)))
    }
}
