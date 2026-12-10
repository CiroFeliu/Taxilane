package dev.taxilane.infrastructure

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import java.io.File

class HerdrAppSettingsFile(
    private val environmentVariable: (String) -> String?,
    private val userHome: String,
) {
    fun alertsOn(): Boolean {
        val settings = runCatching { Json.parseToJsonElement(File(settingsPath()).readText()) as? JsonObject }.getOrNull()
        val sounds = settings?.get("sounds") as? JsonObject
        return (sounds?.get("enabled") as? JsonPrimitive)?.booleanOrNull != false
    }

    fun settingsPath(): String {
        val appHome = environmentVariable(APP_HOME_VARIABLE)?.takeIf { it.isNotBlank() } ?: File(File(userHome, ".config"), "herdr-app").path
        return File(appHome, "settings.json").path
    }

    private companion object {
        const val APP_HOME_VARIABLE = "HERDR_APP_HOME"
    }
}
