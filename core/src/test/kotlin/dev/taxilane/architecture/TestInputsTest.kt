package dev.taxilane.architecture

import kotlin.test.Test
import kotlin.test.assertEquals

class TestInputsTest {

    private val root = "val root = Path.of(\"\").toAbsolutePath().parent"

    private val files = setOf(
        "tools/plugin.toml",
        "docs/guide.md",
        "gradle.properties",
        "app/icons/icon.png",
        "app/build.gradle.kts",
        "app/src/main/kotlin/Main.kt",
        "app/src/main/kotlin/deep/er/Main.kt",
    )

    private fun source(vararg lines: String, sourceSet: String = "test"): KotlinSource =
        KotlinSource("app/src/$sourceSet/kotlin/SampleTest.kt", "app", sourceSet, lines.joinToString("\n") + "\n")

    private fun task(opening: String, vararg inputs: String): String =
        "$opening {\n" + inputs.joinToString("") { "    inputs.files(rootProject.files(\"$it\"))\n" } + "}\n"

    private fun patterns(opening: String, vararg patterns: String): String =
        "$opening {\n    inputs.files(\n        fileTree(rootDir) {\n" + patterns.joinToString("") { "            include(\"$it\")\n" } + "        },\n    )\n}\n"

    private fun violations(source: KotlinSource, gradle: String = task("tasks.test")): List<String> =
        TestInputs.violations(SourceTree(listOf(source), listOf(KotlinSource("app/build.gradle.kts", "app", "gradle", gradle)))) { it in files }

    private fun undeclared(line: Int, file: String, task: String = "test"): String =
        "app/src/$task/kotlin/SampleTest.kt:$line: reads $file, which isn't an input of the $task task in app/build.gradle.kts; " +
            "add it with its whole path from the repository's root, or a cached result hides the change"

    @Test
    fun `a file that isn't an input fails, wherever it is`() {
        val reads = source(root, "val files = listOf(\"tools/plugin.toml\", \"docs/guide.md\")", "val icon = \"icons/icon.png\"")

        assertEquals(
            listOf(undeclared(2, "tools/plugin.toml"), undeclared(2, "docs/guide.md"), undeclared(3, "app/icons/icon.png")),
            violations(reads),
        )
    }

    @Test
    fun `every way to reach the repository counts`() {
        val roots = listOf(
            "File(\"..\")",
            "Paths.get(\"\").toAbsolutePath().parent",
            "Path(\".\").toAbsolutePath().parent",
            "File(\"\").absoluteFile.parentFile",
            "Path.of(\"\")\n.toAbsolutePath()\n.parent",
            "Path.of(\"\").resolve(\"..\")",
            "Path.of(System.getProperty(\"user.dir\")).parent",
        )

        roots.forEach { reach ->
            val reads = source("val root = $reach", "val plugin = root.resolve(\"tools/plugin.toml\")")
            assertEquals(listOf(undeclared(reach.lines().size + 1, "tools/plugin.toml")), violations(reads), reach)
        }
        assertEquals(listOf(undeclared(1, "tools/plugin.toml")), violations(source("val plugin = File(\"../tools/plugin.toml\")")))
    }

    @Test
    fun `a path in pieces counts as the file it names`() {
        val oneLine = source("val plugin = Path.of(\"..\", \"tools\", \"plugin.toml\")")
        val manyLines = source("", "val plugin = Path.of(", "    \"..\",", "    \"tools\",", "    \"plugin.toml\",", ")")

        assertEquals(listOf(undeclared(1, "tools/plugin.toml")), violations(oneLine))
        assertEquals(listOf(undeclared(2, "tools/plugin.toml")), violations(manyLines))
        assertEquals(emptyList(), violations(oneLine, task("tasks.test", "tools/plugin.toml")))
    }

    @Test
    fun `a path relative to the module counts`() {
        val reads = source("val icon = File(\"icons/icon.png\")")

        assertEquals(listOf(undeclared(1, "app/icons/icon.png")), violations(reads))
        assertEquals(emptyList(), violations(reads, task("tasks.test", "app/icons/icon.png")))
    }

    @Test
    fun `files declared by pattern pass`() {
        val reads = source(root, "val files = listOf(\"src/main/kotlin/Main.kt\", \"src/main/kotlin/deep/er/Main.kt\", \"build.gradle.kts\")")

        assertEquals(emptyList(), violations(reads, patterns("tasks.named<Test>(\"test\")", "app/src/**/*.kt", "app/*.gradle.kts")))
        assertEquals(
            listOf(undeclared(2, "app/src/main/kotlin/Main.kt"), undeclared(2, "app/src/main/kotlin/deep/er/Main.kt"), undeclared(2, "app/build.gradle.kts")),
            violations(reads, patterns("tasks.test", "app/*.kt", "*.gradle.kts")),
        )
        assertEquals(emptyList(), violations(reads, patterns("tasks.test", "app/**")))
    }

    @Test
    fun `a pattern outside an include isn't an input, because Gradle doesn't expand it`() {
        val reads = source("val icon = File(\"icons/icon.png\")")

        assertEquals(listOf(undeclared(1, "app/icons/icon.png")), violations(reads, task("tasks.test", "app/icons/*.png")))
    }

    @Test
    fun `files in a declared folder pass`() {
        val reads = source("val icon = File(\"icons/icon.png\")")

        assertEquals(emptyList(), violations(reads, task("tasks.test", "app/icons")))
        assertEquals(listOf(undeclared(1, "app/icons/icon.png")), violations(reads, task("tasks.test", "app/ico")))
    }

    @Test
    fun `a shared fixture is asked to leave the file to its test`() {
        val reads = source("val plugin = File(\"../tools/plugin.toml\")", sourceSet = "testFixtures")

        assertEquals(
            listOf(
                "app/src/testFixtures/kotlin/SampleTest.kt:1: reads tools/plugin.toml from a shared fixture, which runs in the tasks of other modules; " +
                    "open it in the test that needs it and pass it to the fixture",
            ),
            violations(reads, task("tasks.test", "tools/plugin.toml")),
        )
    }

    @Test
    fun `a file named elsewhere in the script isn't an input`() {
        val reads = source("val icon = File(\"icons/icon.png\")")
        val elsewhere = task("tasks.test") + "linux {\n    iconFile.set(project.file(\"app/icons/icon.png\"))\n}\n"

        assertEquals(listOf(undeclared(1, "app/icons/icon.png")), violations(reads, elsewhere))
        assertEquals(listOf(undeclared(1, "app/icons/icon.png")), violations(reads, ""))
    }

    @Test
    fun `each source set is checked against its own task`() {
        val reads = source("val plugin = File(\"../tools/plugin.toml\")", sourceSet = "e2eTest")
        val declared = task("val e2eTestTask = tasks.register<Test>(\"e2eTest\")", "tools/plugin.toml")

        assertEquals(emptyList(), violations(reads, declared))
        assertEquals(listOf(undeclared(1, "tools/plugin.toml", "e2eTest")), violations(reads, task("tasks.test", "tools/plugin.toml")))
    }

    @Test
    fun `every block that configures the task counts`() {
        val reads = source(root, "val files = listOf(\"tools/plugin.toml\", \"docs/guide.md\")")

        assertEquals(emptyList(), violations(reads, task("tasks.test", "tools/plugin.toml") + task("tasks.test", "docs/guide.md")))
    }

    @Test
    fun `sample paths, production code and files that don't exist pass`() {
        val staysInItsModule = source("val folder = Path.of(\"build\")", "val temporary = folder.resolve(\"gradle.properties\")")
        val opensNothing = source("val sample = \"icons/icon.png\"")
        val absolute = source("val file = File(\"\${folder}/out\")", "val sample = folder.resolve(\"build.gradle.kts\")")
        val production = source(root, "val plugin = root.resolve(\"tools/plugin.toml\")", sourceSet = "main")
        val missing = source(root, "val names = listOf(\"tools/other.toml\", \"tools\", \"tools/*.toml\", \"a sentence\", \"/tools/plugin.toml\")")

        listOf(staysInItsModule, opensNothing, absolute, production, missing).forEach { assertEquals(emptyList(), violations(it)) }
    }
}
