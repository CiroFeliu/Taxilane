package dev.taxilane.cli.e2e

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

internal class FakeHerdrApp(history: List<List<String>>) {

    private data class Space(val id: String, val name: String, val folder: String)

    private data class Terminal(val address: String, val space: Space, val folder: String, val agent: String)

    private val spaces = mutableListOf<Space>()
    private val terminals = mutableListOf<Terminal>()

    init {
        history.forEach { apply(it) }
    }

    fun respond(call: List<String>): String = apply(call).toString()

    private fun apply(call: List<String>): JsonObject = when {
        call.firstOrNull() == "status" -> buildJsonObject { put("layout", "main") }
        call.firstOrNull() == "ls" && call.contains("--json") -> buildJsonObject { put("terminals", JsonArray(terminals.map(::terminalJson))) }
        call.firstOrNull() == "ls" -> buildJsonObject { put("spaces", JsonArray(spaces.map(::spaceJson))) }
        call.take(2) == listOf("do", "space.new") -> {
            val space = Space("sp${spaces.size + 1}", call.option("--name").orEmpty(), call.option("--folder").orEmpty()).also(spaces::add)
            launched(space, call)
        }
        call.take(2) == listOf("do", "tab.new") -> launched(spaces.first { it.id == call.option("--space") }, call)
        else -> buildJsonObject { put("ok", true) }
    }

    private fun launched(space: Space, call: List<String>): JsonObject {
        val argv = Json.parseToJsonElement(call.option("--argv").orEmpty()).jsonArray.map { it.jsonPrimitive.content }
        val terminal = Terminal("t${terminals.size + 1}", space, call.option("--folder").orEmpty(), agentOf(argv.last())).also(terminals::add)
        return buildJsonObject {
            put("space", space.id)
            put("tab", "tb${terminals.size}")
            put("terminal", terminal.address)
        }
    }

    private fun terminalJson(terminal: Terminal): JsonObject = buildJsonObject {
        put("address", terminal.address)
        put("agent", terminal.agent)
        put("cwd", terminal.folder)
        put("state", "live")
        put("status", "idle")
        put("where", "${terminal.space.name} / 1")
    }

    private fun spaceJson(space: Space): JsonObject = buildJsonObject {
        put("id", space.id)
        put("name", space.name)
        put("folder", space.folder)
        put("tabs", JsonArray(listOf(buildJsonObject {
            put("terminals", JsonArray(terminals.filter { it.space == space }.map { buildJsonObject { put("terminal", it.address) } }))
        })))
    }
}
