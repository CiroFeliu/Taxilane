package dev.taxilane.cli

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.io.PrintStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StatusVariantsTest {

    private val fixture = MultirepoStatusFixture()
    private val uncheckedNote = "taxilane: couldn't check for running agents, so the ones shown may not be all: "

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    private fun status(workingDirectory: String, vararg args: String): JsonObject {
        val out = StringBuilder()
        assertEquals(0, fixture.run(out, workingDirectory, "status", "--json", *args), fixture.err.toString())
        return json(out.toString())
    }

    private fun firstWatchedLine(workingDirectory: String, vararg args: String): JsonObject {
        val captured = ByteArrayOutputStream()
        val untilEndOfLine = object : OutputStream() {
            private var closed = false

            override fun write(byte: Int) {
                closed = closed || byte == '\n'.code
                if (closed) throw IOException("Broken pipe") else captured.write(byte)
            }
        }
        assertEquals(0, fixture.run(PrintStream(untilEndOfLine), workingDirectory, "status", "--watch", "--json", *args), fixture.err.toString())
        return json(captured.toString())
    }

    private fun assertEveryVariantAgrees(place: String, field: String) {
        val expected = status(place)
        assertEquals(true, field in expected, expected.toString())
        assertEquals(expected, status(fixture.home, place))
        assertEquals(expected, firstWatchedLine(place))
        assertEquals(expected, firstWatchedLine(fixture.home, place))
    }

    private fun text(workingDirectory: String, vararg args: String): String {
        val out = StringBuilder()
        assertEquals(0, fixture.run(out, workingDirectory, "status", *args), fixture.err.toString())
        return out.toString()
    }

    private fun takeNotes(): List<String> = fixture.err.lines().filter { it.isNotEmpty() }.also { fixture.err.clear() }

    private fun assertNotedOnce(document: JsonObject) {
        val problem = document.getValue("agentsProblem").jsonPrimitive.content
        assertTrue(problem.isNotBlank())
        assertEquals(listOf("$uncheckedNote$problem"), takeNotes())
    }

    private fun assertEveryVariantReportsTheProblem() {
        listOf(fixture.repository, fixture.folder).forEach { place ->
            val document = status(place)
            assertNotedOnce(document)
            assertEquals(document, status(fixture.home, place).also(::assertNotedOnce))
            assertEquals(JsonObject(document - "agentsProblem"), firstWatchedLine(place))
            assertEquals(emptyList(), takeNotes())
        }

        val projects = status(fixture.home, "--all").getValue("projects").jsonArray.map { it.jsonObject }
        assertEquals(fixture.projects.size, projects.size)
        assertNotedOnce(projects.first())
        assertEquals(1, projects.map { it["agentsProblem"] }.distinct().size)
        assertEquals(JsonArray(emptyList()), projects.first().getValue("worktrees").jsonArray.first().jsonObject["agents"])
        assertEquals(false, "agentsProblem" in firstWatchedLine(fixture.home, "--all"))
        assertEquals(emptyList(), takeNotes())
    }

    @Test
    fun `every variant but the watch says that agents couldn't be checked`() {
        fixture.git.failsPs = true

        assertEveryVariantReportsTheProblem()
    }

    @Test
    fun `every variant but the watch says that checking the agents ran out of time`() {
        fixture.git.timesOut = { command, _ -> command.first() == "ps" }

        assertEveryVariantReportsTheProblem()
    }

    @Test
    fun `text output says once that agents couldn't be checked`() {
        val places = listOf(listOf(fixture.repository), listOf(fixture.folder), listOf(fixture.home, "--all"))
        val checked = places.map { text(it.first(), *it.drop(1).toTypedArray()) }
        assertEquals(emptyList(), takeNotes())
        fixture.git.failsPs = true

        places.zip(checked).forEach { (place, expected) ->
            assertEquals(expected, text(place.first(), *place.drop(1).toTypedArray()))
            assertEquals(true, takeNotes().single().startsWith(uncheckedNote))
        }
    }

    @Test
    fun `a project that can't be read doesn't hide that agents couldn't be checked`() {
        fixture.git.repositories -= fixture.repositoryNamed(fixture.repository)
        fixture.files.deleteRecursively(fixture.repository)
        fixture.git.failsPs = true

        val (unreadable, read) = status(fixture.home, "--all").getValue("projects").jsonArray.map { it.jsonObject }

        assertEquals(false, "agentsProblem" in unreadable)
        assertNotedOnce(read)
    }

    @Test
    fun `a scan that works leaves the problem out`() {
        val documents = listOf(status(fixture.repository), status(fixture.folder)) +
            status(fixture.home, "--all").getValue("projects").jsonArray.map { it.jsonObject }

        assertEquals(emptyList(), documents.filter { "agentsProblem" in it })
        assertEquals(emptyList(), takeNotes())
    }

    @Test
    fun `every variant prints the same document for a repository`() {
        assertEveryVariantAgrees(fixture.repository, "worktrees")

        val element = status(fixture.home, "--all").getValue("projects").jsonArray.first().jsonObject
        assertEquals(status(fixture.repository), JsonObject(element - setOf("name", "id", "error")))
    }

    @Test
    fun `every variant prints the groups of a multirepo folder that isn't a repository`() =
        assertEveryVariantAgrees(fixture.folder, "groups")

    @Test
    fun `every variant prints the groups of a multirepo folder that is a repository`() {
        fixture.repositoryAt(fixture.folder)

        assertEveryVariantAgrees(fixture.folder, "groups")
    }

    @Test
    fun `every variant prints one repository's document inside a multirepo's repository`() =
        assertEveryVariantAgrees(fixture.app, "worktrees")

    @Test
    fun `every variant prints one repository's document when another of its multirepo is missing`() {
        fixture.git.repositories -= fixture.repositoryNamed(fixture.api)
        fixture.files.deleteRecursively(fixture.api)

        assertEveryVariantAgrees(fixture.app, "worktrees")
    }
}
