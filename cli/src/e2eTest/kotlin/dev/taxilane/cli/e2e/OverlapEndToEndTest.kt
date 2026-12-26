package dev.taxilane.cli.e2e

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OverlapEndToEndTest {

    private val sandbox = Sandbox()
    private val repository = sandbox.repository(
        "main-repo",
        mapOf(
            "README.md" to "main-repo\n",
            "src/App.kt" to "app\n",
            "build.gradle.kts" to "build\n",
            "docs/roadmap.md" to "roadmap\n",
            ".taxilane.json" to """{ "overlap": { "ignore": ["docs/roadmap*.md"] } }""" + "\n",
        ),
    )
    private val worktreesRoot = sandbox.root.resolve("main-repo-worktrees")

    @AfterTest
    fun cleanUp() = sandbox.close()

    private fun fileLines(output: String): List<String> = output.lines().filter { it.isNotEmpty() && !it.startsWith(" ") }

    @Test
    fun `lists the files two worktrees change against their base, from commits, edits and new files`() {
        sandbox.taxilaneSucceeds(repository, "project", "add")
        sandbox.taxilaneSucceeds(repository, "new", "TASK-1")
        sandbox.taxilaneSucceeds(repository, "new", "TASK-2")
        val task1 = worktreesRoot.resolve("TASK-1")
        val task2 = worktreesRoot.resolve("TASK-2")
        sandbox.commit(task1, "src/App.kt", "app from TASK-1\n", "Change the app")
        sandbox.write(task1, "src/New.kt", "new\n")
        sandbox.write(task1, "docs/roadmap.md", "roadmap from TASK-1\n")
        sandbox.write(task2, "src/App.kt", "app from TASK-2\n")
        sandbox.write(task2, "src/New.kt", "new\n")
        sandbox.write(task2, "docs/roadmap.md", "roadmap from TASK-2\n")
        sandbox.commit(task2, "README.md", "readme from TASK-2\n", "Change the readme")
        sandbox.commit(repository, "build.gradle.kts", "build on main\n", "Change the build")
        sandbox.write(task1, "build.gradle.kts", "build from TASK-1\n")

        assertEquals(listOf("src/App.kt", "src/New.kt"), fileLines(sandbox.taxilaneSucceeds(repository, "overlap").output))
        assertEquals(
            listOf("docs/roadmap.md", "src/App.kt", "src/New.kt"),
            fileLines(sandbox.taxilaneSucceeds(task1, "overlap", "--all").output),
        )

        val json = Json.parseToJsonElement(sandbox.taxilaneSucceeds(task2, "overlap", "--json").stdout).jsonObject
        val app = json.getValue("files").jsonArray.first().jsonObject
        assertEquals("src/App.kt", app.getValue("path").jsonPrimitive.content)
        assertEquals(listOf("conflict", "clean"), json.getValue("files").jsonArray.map { it.jsonObject.getValue("merge").jsonPrimitive.content })
        assertEquals(
            listOf("feature/TASK-1" to "main", "feature/TASK-2" to "main"),
            app.getValue("worktrees").jsonArray.map { it.jsonObject.getValue("branch").jsonPrimitive.content to it.jsonObject.getValue("base").jsonPrimitive.content },
        )
    }

    @Test
    fun `says so when no file is shared`() {
        sandbox.taxilaneSucceeds(repository, "project", "add")
        sandbox.taxilaneSucceeds(repository, "new", "TASK-1")
        sandbox.write(worktreesRoot.resolve("TASK-1"), "src/App.kt", "app from TASK-1\n")

        assertEquals("No file is changed by more than one worktree.", sandbox.taxilaneSucceeds(repository, "overlap").output)
    }

    @Test
    fun `an overlap interrupted while it merges leaves no temporary repository`() {
        if (Sandbox.isWindows) return
        sandbox.taxilaneSucceeds(repository, "project", "add")
        listOf("TASK-1", "TASK-2").forEach { task ->
            sandbox.taxilaneSucceeds(repository, "new", task)
            sandbox.write(worktreesRoot.resolve(task), "src/App.kt", "app from $task\n")
        }
        val temporary = sandbox.root.resolve("temporary").createDirectories()
        val merging = sandbox.root.resolve("merging")
        gitThatHangsWhenMerging(merging)
        val options = "-Duser.home=${sandbox.home} -Djava.io.tmpdir=$temporary"

        val overlap = sandbox.startTaxilane(repository, "overlap", environment = mapOf("TAXILANE_OPTS" to options))
        try {
            assertTrue(eventually { merging.exists() }, "overlap never reached the merge")
            assertEquals(1, temporaryRepositories(temporary).size)
            overlap.destroy()

            assertTrue(overlap.waitFor(WAIT_SECONDS, TimeUnit.SECONDS), "overlap didn't end after the interruption")
        } finally {
            overlap.descendants().forEach { it.destroyForcibly() }
            overlap.destroyForcibly()
        }

        assertEquals(TERMINATED, overlap.exitValue())
        assertEquals(emptyList(), temporaryRepositories(temporary))
    }

    private fun temporaryRepositories(folder: Path): List<String> =
        folder.listDirectoryEntries("taxilane-overlap*").map { it.name }

    private fun gitThatHangsWhenMerging(marker: Path) {
        val git = System.getenv("PATH").split(File.pathSeparator).map { File(it, "git") }.first { it.canExecute() }
        val script = """
            #!/bin/sh
            for argument in "${'$'}@"; do
              if [ "${'$'}argument" = merge-tree ]; then
                : > "$marker"
                exec sleep $WAIT_SECONDS
              fi
            done
            exec "$git" "${'$'}@"
        """.trimIndent()
        sandbox.write(sandbox.pathFolder, "git", script + "\n").toFile().setExecutable(true)
    }

    private fun eventually(condition: () -> Boolean): Boolean {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS)
        while (!condition()) {
            if (System.nanoTime() > deadline) return false
            Thread.sleep(POLL_MILLIS)
        }
        return true
    }

    private companion object {
        const val WAIT_SECONDS = 60L
        const val POLL_MILLIS = 20L
        const val TERMINATED = 143
    }
}
