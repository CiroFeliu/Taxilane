package dev.taxilane.cli

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

internal class JsonContract(outputs: Map<String, List<JsonObject>>) {

    private val typesByOutput: Map<String, Map<String, Set<String>>> = outputs.mapValues { (_, samples) -> typesByField(samples) }

    private val typesByField: Map<String, Map<String, Set<String>>> = typesByOutput.values.flatMap { it.keys }.distinct().sorted().associateWith { field ->
        typesByOutput.mapNotNull { (output, types) -> types[field]?.let { output to it } }.toMap()
    }

    val clashes: Map<String, Map<String, Set<String>>> =
        typesByField.mapValues { (_, types) -> types.filterValues { it.isNotEmpty() } }.filterValues { it.values.flatten().distinct().size > 1 }

    val untypedNextToATyped: Map<String, Set<String>> =
        typesByField.filterValues { types -> types.values.any { it.isNotEmpty() } }
            .mapValues { (_, types) -> types.filterValues { it.isEmpty() }.keys }
            .filterValues { it.isNotEmpty() }

    private fun typesByField(samples: List<JsonObject>): Map<String, Set<String>> =
        samples.flatMap { sample -> sample.flatMap { (key, value) -> typesIn(key, value) } }
            .groupBy({ (path, _) -> fieldInItsContainer(path) }, { it.second })
            .mapValues { (_, types) -> types.filterNotNull().toSet() }

    private fun fieldInItsContainer(path: String): String = path.split('.').takeLast(2).joinToString(".")

    private fun typesIn(path: String, element: JsonElement): List<Pair<String, String?>> = when (element) {
        JsonNull -> listOf(path to null)
        is JsonObject -> listOf(path to "object") + element.flatMap { (key, value) -> typesIn("$path.$key", value) }
        is JsonArray -> listOf(path to "list") + if (element.isEmpty()) listOf("$path[]" to null) else element.flatMap { typesIn("$path[]", it) }
        is JsonPrimitive -> listOf(path to primitiveType(element))
    }

    private fun primitiveType(primitive: JsonPrimitive): String = when {
        primitive.isString -> "string"
        primitive.booleanOrNull != null -> "boolean"
        else -> "number"
    }
}
