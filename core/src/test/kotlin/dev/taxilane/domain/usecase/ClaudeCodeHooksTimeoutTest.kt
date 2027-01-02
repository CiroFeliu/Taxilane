package dev.taxilane.domain.usecase

import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.model.HooksInstallState
import dev.taxilane.domain.model.UserFile
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ClaudeCodeHooksTimeoutTest {

    private val path = "/home/dev/.claude/settings.json"
    private val files = InMemoryFileManager()
    private val hooks = ClaudeCodeHooks(files)

    private fun written(): JsonObject = Json.parseToJsonElement(files.readText(path)!!).jsonObject

    private fun taxilaneHooks(event: String): List<JsonObject> =
        written().getValue("hooks").jsonObject.getValue(event).jsonArray
            .flatMap { it.jsonObject.getValue("hooks").jsonArray }
            .map { it.jsonObject }

    private fun sessionEndTimeout(): String? = taxilaneHooks("SessionEnd").single()["timeout"]?.toString()

    private fun installedWithSessionEnd(hook: String) {
        hooks.install(UserFile(path)).getOrThrow()
        val all = written().getValue("hooks").jsonObject
        val sessionEnd: JsonElement = Json.parseToJsonElement("""[{"hooks":[$hook]}]""")
        files.writeText(path, JsonObject(mapOf("hooks" to JsonObject(all + ("SessionEnd" to sessionEnd)))).toString())
    }

    private fun state(): HooksInstallState = hooks.status(path).getOrThrow().state

    @Test
    fun `the SessionEnd hook Taxilane wants has a time limit Claude Code honours`() {
        val timeout = assertNotNull(ClaudeCodeHooks.DESIRED.single { it.event == "SessionEnd" }.timeout)

        assertTrue(timeout > CLAUDE_CODE_DEFAULT_SECONDS && timeout <= CLAUDE_CODE_MAXIMUM_SECONDS, "timeout of $timeout seconds")
    }

    @Test
    fun `the SessionEnd hook is installed with its time limit and the others without one`() {
        hooks.install(UserFile(path)).getOrThrow()

        assertEquals("10", sessionEndTimeout())
        assertEquals("taxilane hook agent-state", taxilaneHooks("SessionEnd").single().getValue("command").jsonPrimitive.content)
        assertNull(taxilaneHooks("Stop").single()["timeout"])
        assertEquals(HooksInstallState.INSTALLED, state())
    }

    @Test
    fun `a SessionEnd hook without a time limit is outdated and gets it`() {
        installedWithSessionEnd("""{"type":"command","command":"taxilane hook agent-state"}""")
        val stop = taxilaneHooks("Stop")

        val status = hooks.status(path).getOrThrow()
        val preview = hooks.install(UserFile(path)).getOrThrow()

        assertEquals(HooksInstallState.OUTDATED, status.state)
        assertEquals(listOf("SessionEnd"), status.events)
        assertEquals(listOf(HookReplacement("SessionEnd", listOf("taxilane hook agent-state"), "taxilane hook agent-state")), preview.replaced)
        assertTrue(preview.added.isEmpty() && preview.removed.isEmpty())
        assertEquals("10", sessionEndTimeout())
        assertEquals(stop, taxilaneHooks("Stop"))
        assertEquals(HooksInstallState.INSTALLED, state())
    }

    @Test
    fun `a shorter time limit is replaced`() {
        installedWithSessionEnd("""{"type":"command","command":"taxilane hook agent-state","timeout":5}""")

        assertEquals(HooksInstallState.OUTDATED, state())
        hooks.install(UserFile(path)).getOrThrow()

        assertEquals("10", sessionEndTimeout())
    }

    @Test
    fun `a time limit that isn't a number is replaced`() {
        listOf("\"30\"", "true", "{}").forEach { timeout ->
            installedWithSessionEnd("""{"type":"command","command":"taxilane hook agent-state","timeout":$timeout}""")

            assertEquals(HooksInstallState.OUTDATED, state(), timeout)
            hooks.install(UserFile(path)).getOrThrow()

            assertEquals("10", sessionEndTimeout(), timeout)
        }
    }

    @Test
    fun `a longer time limit set by hand is kept`() {
        installedWithSessionEnd("""{"type":"command","command":"taxilane hook agent-state","timeout":30}""")
        val before = files.readText(path)

        assertEquals(HooksInstallState.INSTALLED, state())
        assertTrue(hooks.install(UserFile(path)).getOrThrow().isEmpty)

        assertEquals(before, files.readText(path))
    }

    @Test
    fun `a longer time limit survives the hook being rewritten`() {
        installedWithSessionEnd(
            """{"type":"command","command":"shogun hook agent-state","timeout":12.5},{"type":"command","command":"shogun hook agent-state","timeout":45}""",
        )

        hooks.install(UserFile(path)).getOrThrow()

        assertEquals("taxilane hook agent-state", taxilaneHooks("SessionEnd").single().getValue("command").jsonPrimitive.content)
        assertEquals("45", sessionEndTimeout())
        assertEquals(HooksInstallState.INSTALLED, state())
    }

    @Test
    fun `adding the time limit keeps the hook's other fields and its neighbours`() {
        val others = """"text",{"hooks":"x"},{"hooks":[{"type":"command","command":"say bye"},"""
        hooks.install(UserFile(path)).getOrThrow()
        val all = written().getValue("hooks").jsonObject
        val sessionEnd = """[$others{"type":"command","command":"taxilane hook agent-state","shell":"powershell"}]}]"""
        files.writeText(path, JsonObject(mapOf("hooks" to JsonObject(all + ("SessionEnd" to Json.parseToJsonElement(sessionEnd))))).toString())

        assertEquals(HooksInstallState.OUTDATED, state())
        hooks.install(UserFile(path)).getOrThrow()

        val expected = """[$others{"type":"command","command":"taxilane hook agent-state","shell":"powershell","timeout":10}]}]"""
        assertEquals(Json.parseToJsonElement(expected), written().getValue("hooks").jsonObject.getValue("SessionEnd"))
        assertEquals(HooksInstallState.INSTALLED, state())
    }

    @Test
    fun `a duplicate is removed keeping the longer time limit`() {
        installedWithSessionEnd(
            """{"type":"command","command":"taxilane hook agent-state","timeout":30},{"type":"command","command":"taxilane hook agent-state"}""",
        )

        hooks.install(UserFile(path)).getOrThrow()

        assertEquals("30", sessionEndTimeout())
        assertEquals(HooksInstallState.INSTALLED, state())
    }

    @Test
    fun `a shorter time limit doesn't survive the hook being rewritten`() {
        installedWithSessionEnd("""{"type":"command","command":"shogun hook agent-state","timeout":3}""")

        hooks.install(UserFile(path)).getOrThrow()

        assertEquals("10", sessionEndTimeout())
    }

    @Test
    fun `a time limit on a hook that needs none is ignored and kept`() {
        hooks.install(UserFile(path)).getOrThrow()
        val all = written().getValue("hooks").jsonObject
        val stop = Json.parseToJsonElement("""[{"hooks":[{"type":"command","command":"taxilane hook agent-state","timeout":2}]}]""")
        files.writeText(path, JsonObject(mapOf("hooks" to JsonObject(all + ("Stop" to stop)))).toString())
        val before = files.readText(path)

        assertEquals(HooksInstallState.INSTALLED, state())
        assertTrue(hooks.install(UserFile(path)).getOrThrow().isEmpty)

        assertEquals(before, files.readText(path))
    }

    private companion object {
        const val CLAUDE_CODE_DEFAULT_SECONDS = 1.5
        const val CLAUDE_CODE_MAXIMUM_SECONDS = 60
    }
}
