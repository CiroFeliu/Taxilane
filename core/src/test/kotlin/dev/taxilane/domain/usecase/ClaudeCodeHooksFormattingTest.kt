package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeFileManager
import dev.taxilane.domain.model.HooksInstallState
import dev.taxilane.domain.model.UserFile
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class ClaudeCodeHooksFormattingTest {

    private val path = "/home/dev/projects/main-repo/.claude/settings.json"
    private val files = FakeFileManager()
    private val hooks = ClaudeCodeHooks(files)
    private val fourSpaces = Json {
        prettyPrint = true
        prettyPrintIndent = "    "
    }
    private val permissionsLine = "    \"permissions\": {\"allow\": [\"Bash(ls)\"]},\n"

    private val legacySettings = """
        {
            "permissions": {"allow": ["Bash(ls)"]},
            "hooks": {
                "SessionStart": [
                    {
                        "hooks": [
                            {
                                "type": "command",
                                "command": "shogun hook session-start"
                            }
                        ]
                    }
                ],
                "Stop": [
                    {
                        "hooks": [
                            {
                                "type": "command",
                                "command": "say done"
                            }
                        ]
                    }
                ]
            }
        }
    """.trimIndent()

    private fun withPermissions(settings: JsonObject): String =
        fourSpaces.encodeToString(JsonObject.serializer(), settings).replaceFirst("{\n", "{\n$permissionsLine")

    private fun installedSettings(): JsonObject {
        val scratch = "/home/dev/scratch.json"
        hooks.install(UserFile(scratch)).getOrThrow()
        return Json.parseToJsonElement(files.readText(scratch)!!).jsonObject
    }

    private fun hooksOf(settings: JsonObject): JsonObject = settings.getValue("hooks").jsonObject

    private fun withHooks(settings: JsonObject, hooks: Map<String, kotlinx.serialization.json.JsonElement>): JsonObject =
        JsonObject(settings + ("hooks" to JsonObject(hooks)))

    @Test
    fun `replacing legacy hooks changes only their command lines`() {
        files.writeText(path, legacySettings)

        hooks.replaceLegacy(UserFile(path)).getOrThrow()

        assertEquals(legacySettings.replace("shogun hook ", "taxilane hook "), files.readText(path))
    }

    @Test
    fun `installing one missing event only adds that event`() {
        val installed = installedSettings()
        val withoutNotification = withHooks(installed, hooksOf(installed).filterKeys { it != "Notification" })
        files.writeText(path, withPermissions(withoutNotification))

        hooks.install(UserFile(path)).getOrThrow()

        val expected = withHooks(withoutNotification, hooksOf(withoutNotification) + ("Notification" to hooksOf(installed).getValue("Notification")))
        assertEquals(withPermissions(expected), files.readText(path))
        assertEquals(HooksInstallState.INSTALLED, hooks.status(path).getOrThrow().state)
    }

    @Test
    fun `uninstalling removes only the hooks member`() {
        files.writeText(path, withPermissions(installedSettings()))

        hooks.uninstall(UserFile(path)).getOrThrow()

        assertEquals("{\n    \"permissions\": {\"allow\": [\"Bash(ls)\"]}\n}", files.readText(path))
    }
}
