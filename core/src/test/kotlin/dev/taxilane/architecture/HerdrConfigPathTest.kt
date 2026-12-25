package dev.taxilane.architecture

import kotlin.test.Test
import kotlin.test.assertEquals

class HerdrConfigPathTest {

    private fun source(path: String, sourceSet: String, vararg lines: String): KotlinSource =
        KotlinSource(path, path.substringBefore('/'), sourceSet, lines.joinToString("\n") + "\n")

    private fun violatingLines(source: KotlinSource): List<Int> =
        HerdrConfigPath.violations(SourceTree(listOf(source), emptyList())).map {
            assertEquals("resolves Herdr's config path; take it from HerdrConfigSource.configPath()", it.substringAfter(": "))
            it.substringBefore(": ").substringAfterLast(':').toInt()
        }

    private fun useCase(vararg lines: String): KotlinSource =
        source("core/src/main/kotlin/dev/taxilane/domain/usecase/Colors.kt", "main", *lines)

    @Test
    fun `Herdr's config path built by hand fails, in one literal, on one line or across lines`() {
        assertEquals(
            listOf(1, 3, 7, 10),
            violatingLines(
                useCase(
                    "val joined = joinPath(home, \".config\", \"herdr\", \"config.toml\")",
                    "",
                    "val whole = \"~/.config/herdr/config.toml\"",
                    "",
                    "val folder = File(",
                    "    File(base, \"herdr\"),",
                    "    \"config.toml\",",
                    ")",
                    "",
                    "val file = File(\"\$home/.config/herdr/\", \"/config.toml\")",
                ),
            ),
        )
    }

    @Test
    fun `reading the variable that overrides the path fails`() {
        assertEquals(listOf(1), violatingLines(useCase("const val CONFIG_PATH_VARIABLE = \"HERDR_CONFIG_PATH\"")))
    }

    @Test
    fun `other tools' configs, the resolver and tests pass`() {
        val path = "val path = joinPath(home, \"herdr\", \"config.toml\")"
        assertEquals(emptyList(), violatingLines(useCase("val path = joinPath(home, \".codex\", \"config.toml\")", "val other = \"codex/config.toml\"", "val runner = \"herdr\"")))
        assertEquals(emptyList(), violatingLines(useCase("val runner = \"herdr\"", "", "", "val path = joinPath(home, \".codex\", \"config.toml\")")))
        assertEquals(emptyList(), violatingLines(source(HerdrConfigPath.RESOLVER, "main", path)))
        assertEquals(emptyList(), violatingLines(source("core/src/test/kotlin/dev/taxilane/ColorsTest.kt", "test", path)))
    }
}
