package dev.taxilane.cli

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.io.PrintStream
import kotlin.test.Test
import kotlin.test.assertEquals

class StatusVariantsTest {

    private val fixture = MultirepoStatusFixture()

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    private fun status(workingDirectory: String, vararg args: String): JsonObject {
        val out = StringBuilder()
        assertEquals(0, fixture.run(out, workingDirectory, "status", "--json", *args), fixture.err.toString())
        return json(out.toString())
    }

    private fun firstWatchedLine(workingDirectory: String, vararg args: String): JsonObject {
        val captured = ByteArrayOutputStream()
        val untilEndOfLine = object : OutputStream() {
            override fun write(byte: Int) = if (byte == '\n'.code) throw IOException("Broken pipe") else captured.write(byte)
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
