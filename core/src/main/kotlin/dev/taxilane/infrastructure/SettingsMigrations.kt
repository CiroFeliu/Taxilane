package dev.taxilane.infrastructure

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

internal object SettingsMigrations {

    val all: List<(JsonElement) -> JsonElement> = listOf(::roomForKotlinDaemon)

    fun roomForKotlinDaemon(element: JsonElement): JsonElement {
        val root = element as? JsonObject
        val resources = root?.get(RESOURCES) as? JsonObject
        val custom = resources?.get(CUSTOM) as? JsonObject
        val limit = (custom?.get(GRADLE_DAEMONS) as? JsonPrimitive)?.intOrNull
        return limit?.let {
            val raisedCustom = JsonObject(custom + (GRADLE_DAEMONS to JsonPrimitive(it + 1)))
            JsonObject(root + (RESOURCES to JsonObject(resources + (CUSTOM to raisedCustom))))
        } ?: element
    }

    private const val RESOURCES = "resources"
    private const val CUSTOM = "custom"
    private const val GRADLE_DAEMONS = "gradleDaemons"
}
