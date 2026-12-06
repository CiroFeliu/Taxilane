package dev.taxilane.cli.e2e

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.readText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UninstallEndToEndTest {

    private val sandbox = Sandbox()
    private val home = sandbox.home
    private val codexHome = home.resolve(".codex")
    private val environment = mapOf("CODEX_HOME" to codexHome.toString())
    private val settings = home.resolve(".claude").resolve("settings.json")
    private val taxilaneFolder = home.resolve(".taxilane")

    @AfterTest
    fun cleanUp() = sandbox.close()

    private fun succeeds(vararg arguments: String): ProcessResult =
        sandbox.taxilane(home, *arguments, environment = environment).also { check(it.exitCode == 0) { it.describe() } }

    private fun listed(): List<Pair<String, String>> {
        val json = Json.parseToJsonElement(succeeds("uninstall", "--json").stdout).jsonObject
        assertEquals("false", json.getValue("applied").jsonPrimitive.content)
        return json.getValue("items").jsonArray.map { it.jsonObject }
            .map { it.getValue("kind").jsonPrimitive.content to it.getValue("path").jsonPrimitive.content }
    }

    @Test
    fun `uninstall lists everything Taxilane added in the sandbox without removing it`() {
        Files.createDirectories(settings.parent)
        Files.writeString(settings, "{\n  \"model\": \"opus\"\n}\n")
        succeeds("hooks", "install", "--yes")
        succeeds("guide", "install", "--agent", "codex", "--yes")
        succeeds("guide", "install", "--agent", "gemini", "--yes")
        succeeds("simulator", "gradle-init", "install", "--yes")
        Files.createDirectories(taxilaneFolder)

        val items = listed().filterNot { it.first == "command-line-tool" }

        assertEquals(
            listOf("claude-hooks", "codex-guide", "gemini-guide", "gradle-init-script", "taxilane-folder"),
            items.map { it.first },
        )
        assertTrue(items.all { Path.of(it.second).startsWith(home) }, items.toString())
        assertTrue(settings.readText().contains("taxilane hook"))
        assertTrue(Files.exists(taxilaneFolder))
    }

    @Test
    fun `on a clean machine uninstall lists nothing in the sandbox and creates no Taxilane folder`() {
        val items = listed().filterNot { it.first == "command-line-tool" }

        assertEquals(emptyList(), items)
        assertFalse(Files.exists(taxilaneFolder))
    }
}
