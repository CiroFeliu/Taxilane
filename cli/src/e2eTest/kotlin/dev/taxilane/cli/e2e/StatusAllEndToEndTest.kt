package dev.taxilane.cli.e2e

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StatusAllEndToEndTest {

    private val sandbox = Sandbox()
    private val first = sandbox.repository("main-repo")
    private val second = sandbox.repository("other-repo")

    @AfterTest
    fun cleanUp() = sandbox.close()

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    @Test
    fun `all reads every registered project in one run from outside a repository`() {
        sandbox.taxilaneSucceeds(first, "project", "add")
        sandbox.taxilaneSucceeds(second, "project", "add")
        sandbox.taxilaneSucceeds(first, "new", "TASK-1")
        val inside = listOf(first, second).map { json(sandbox.taxilaneSucceeds(it, "status", "--json").stdout) }

        val all = json(sandbox.taxilaneSucceeds(sandbox.home, "status", "--all", "--json").stdout)

        val projects = all.getValue("projects").jsonArray.map { it.jsonObject }
        assertEquals(listOf("main-repo", "other-repo"), projects.map { it.getValue("name").jsonPrimitive.content })
        projects.zip(inside).forEach { (element, status) ->
            assertEquals(JsonNull, element.getValue("error"))
            assertEquals(status, JsonObject(element - setOf("name", "id", "error")))
        }
    }

    @Test
    fun `watch prints a line when a commit changes the status and ends at the next line after its reader goes away`() {
        val process = ProcessBuilder(Sandbox.launcher().toString(), "status", "--watch", "--json", "--interval", "1")
            .directory(first.toFile())
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .also { it.environment().apply { clear(); putAll(sandbox.environment()) } }
            .start()
        try {
            val lines = process.inputStream.bufferedReader()
            val initial = json(lines.readLine())
            assertEquals(1, initial.getValue("worktrees").jsonArray.size)

            sandbox.write(first, "dirty.txt", "dirty\n")
            sandbox.commit(first, "NOTES.md", "notes\n", "Add notes")
            val next = json(lines.readLine())

            assertTrue(next != initial, next.toString())
            process.inputStream.close()
            sandbox.commit(first, "MORE.md", "more\n", "Add more notes")
            assertTrue(process.waitFor(Sandbox.PROCESS_TIMEOUT_SECONDS, TimeUnit.SECONDS), "the watch didn't end")
            assertEquals(0, process.exitValue())
        } finally {
            process.destroyForcibly()
        }
    }
}
