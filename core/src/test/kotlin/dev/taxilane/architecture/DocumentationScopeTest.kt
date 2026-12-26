package dev.taxilane.architecture

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DocumentationScopeTest {

    private val script = """
        case "${'$'}file" in
          docs/guide/a.md | docs/guide/b.md)
            suite=true
            ;;
          docs/* | mkdocs.yml | *.md)
            docs=true
            ;;
          *)
            suite=true
            ;;
        esac
    """.trimIndent()

    private val root = "val root = Path.of(\"\").toAbsolutePath().parent"

    private val readsBoth = source("cli/src/test/kotlin/GuideTest.kt", root, "val guides = listOf(\"docs/guide/a.md\", \"docs/guide/b.md\")")

    private fun source(path: String, vararg lines: String): KotlinSource =
        KotlinSource(path, path.substringBefore('/'), path.split('/')[2], lines.joinToString("\n") + "\n")

    private val gradleScript = gradleScript("docs/guide/a.md", "docs/guide/b.md")

    private val files = setOf("docs/guide/a.md", "docs/guide/b.md", "docs/c.txt", "mkdocs.yml", "README.md", "docs/roadmap.md")

    private fun gradleScript(vararg inputs: String): KotlinSource =
        KotlinSource("cli/build.gradle.kts", "cli", "gradle", inputs.joinToString("\n") { "inputs.file(\"$it\")" } + "\n")

    private fun violations(vararg sources: KotlinSource, gradle: KotlinSource = gradleScript): List<String> =
        DocumentationScope.of(script).violations(SourceTree(sources.toList(), listOf(gradle))) { it in files }

    private fun missing(location: String, page: String): String =
        "$location: reads $page, which .github/tests/docs-only.sh counts as documentation no test reads; add it to the pages that run the suite"

    private fun notAFile(location: String, page: String): String =
        "$location: \"$page\" isn't a documentation file; name each page a test reads with its whole path from the repository's root"

    @Test
    fun `the pages tests read pass when the script and the build list them`() {
        assertEquals(emptyList(), violations(readsBoth))
    }

    @Test
    fun `a documentation file the script doesn't list fails, wherever it is`() {
        val other = source("core/src/test/kotlin/OtherTest.kt", root, "val files = listOf(\"docs/c.txt\", \"mkdocs.yml\", \"README.md\", \"build.gradle.kts\")")

        assertEquals(
            listOf("docs/c.txt", "mkdocs.yml", "README.md").map { missing("core/src/test/kotlin/OtherTest.kt:2", it) },
            violations(readsBoth, other),
        )
    }

    @Test
    fun `every way to reach the repository counts`() {
        val roots = listOf("File(\"..\")", "Path.of(\".\")", "Paths.get(\"\")", "Path(\"..\")", "System.getProperty(\"user.dir\")")
        roots.forEach { reach ->
            val other = source("cli/src/test/kotlin/OtherTest.kt", "val root = $reach", "val page = root.resolve(\"docs/roadmap.md\")")
            assertEquals(listOf(missing("cli/src/test/kotlin/OtherTest.kt:2", "docs/roadmap.md")), violations(readsBoth, other), reach)
        }
        val relative = source("cli/src/test/kotlin/OtherTest.kt", "val page = File(\"../docs/roadmap.md\")")
        assertEquals(listOf(missing("cli/src/test/kotlin/OtherTest.kt:1", "docs/roadmap.md")), violations(readsBoth, relative))
    }

    @Test
    fun `a page that isn't an input of its module's tests fails`() {
        assertEquals(
            listOf("cli/src/test/kotlin/GuideTest.kt:2: reads docs/guide/b.md, which isn't an input of the test task in cli/build.gradle.kts; add it, or a cached result hides the change"),
            violations(readsBoth, gradle = gradleScript("docs/guide/a.md")),
        )
    }

    @Test
    fun `folders, templates and paths in pieces fail`() {
        val other = source(
            "core/src/test/kotlin/OtherTest.kt",
            root,
            "val folder = root.resolve(\"docs\")",
            "val nested = root.resolve(\"docs/guide\")",
            "val templated = root.resolve(\"docs/guide/\${page}\")",
            "val pieces = root.resolve(folder).resolve(\"index.md\")",
        )

        assertEquals(
            listOf("docs", "docs/guide", "docs/guide/", "index.md").mapIndexed { index, page -> notAFile("core/src/test/kotlin/OtherTest.kt:${index + 2}", page) },
            violations(readsBoth, other),
        )
    }

    @Test
    fun `a listed page no test reads fails`() {
        val readsOne = source("cli/src/test/kotlin/GuideTest.kt", root, "val guide = \"docs/guide/a.md\"")

        assertEquals(
            listOf(".github/tests/docs-only.sh: runs the suite for docs/guide/b.md, but no test that reads the repository names it; remove it only if none reads it"),
            violations(readsOne),
        )
    }

    @Test
    fun `sample paths and production code pass`() {
        val sample = source("core/src/test/kotlin/SampleTest.kt", "val ignored = \"docs/roadmap.md\"")
        val production = source("core/src/main/kotlin/Production.kt", root, "val page = \"docs/roadmap.md\"")

        assertEquals(emptyList(), violations(readsBoth, sample, production))
    }

    @Test
    fun `a script with other branches is refused`() {
        assertFailsWith<IllegalArgumentException> { DocumentationScope.of("case x in\n  docs/*)\n    ;;\n  *)\n    ;;\nesac") }
        assertFailsWith<IllegalArgumentException> { DocumentationScope.of("") }
    }
}
