package dev.taxilane.infrastructure

import dev.taxilane.domain.io.HerdrAppConfigSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File

class HerdrAppSettingsFile(
    private val environmentVariable: (String) -> String?,
    private val userHome: String,
) : HerdrAppConfigSource {

    override fun worktreesRoot(): String? {
        val file = File(settingsPath())
        val settings = if (file.isFile) runCatching { Json.parseToJsonElement(file.readText()) }.getOrNull() as? JsonObject ?: return null else null
        return expandHome(settings?.let(::configuredDirectory) ?: DEFAULT_WORKTREES_ROOT)
    }

    fun settingsPath(): String {
        val home = environmentVariable(APP_HOME_VARIABLE)?.takeIf { it.isNotBlank() }
            ?: File(File(userHome, ".config"), "herdr-app").path
        return File(home, SETTINGS_FILE).path
    }

    private fun configuredDirectory(settings: JsonObject): String? {
        val directory = (settings["worktrees"] as? JsonObject)?.get("directory") as? JsonPrimitive
        return directory?.takeIf { it.isString && it.content.isNotBlank() }?.content
    }

    private fun expandHome(path: String): String = when {
        path == "~" -> userHome
        path.startsWith("~/") || path.startsWith("~\\") -> File(userHome, path.drop(2)).path
        else -> path
    }

    companion object {
        const val DEFAULT_WORKTREES_ROOT = "~/.herdr/worktrees"
        private const val APP_HOME_VARIABLE = "HERDR_APP_HOME"
        private const val SETTINGS_FILE = "settings.json"
    }
}
