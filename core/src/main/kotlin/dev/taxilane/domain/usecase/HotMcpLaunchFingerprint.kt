package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.model.HotMcpLaunch
import java.security.MessageDigest

internal class HotMcpLaunchFingerprint(private val fileManager: FileManager) {

    fun of(readerFingerprint: String, launch: HotMcpLaunch): String {
        val watched = launch.buildFiles + launch.buildLogicFolders.flatMap { filesUnder(it, insideSources = false, ancestors = emptyList()) }
        val stamps = watched.distinct().sorted().map { "$it ${fileManager.lastModifiedMillis(it)}" }
        return MessageDigest.getInstance("SHA-256")
            .digest((listOf(readerFingerprint) + stamps).joinToString("\n").toByteArray())
            .joinToString("") { "%02x".format(it) }
    }

    private fun filesUnder(folder: String, insideSources: Boolean, ancestors: List<String>): List<String> {
        val names = fileManager.listNames(folder).orEmpty()
        val onlySources = insideSources && names.none { it in BUILD_SCRIPTS }
        val opened = ancestors + folder
        return names
            .filterNot { it.startsWith(".") || (!onlySources && it in OUTPUT_FOLDERS) }
            .flatMap { name ->
                val path = "$folder/$name"
                when {
                    !fileManager.isDirectory(path) -> listOf(path)
                    opened.any { fileManager.isSymbolicLinkTo(path, it) } -> emptyList()
                    else -> filesUnder(path, onlySources || name == SOURCES_FOLDER, opened)
                }
            }
    }
}

private const val SOURCES_FOLDER = "src"
private val OUTPUT_FOLDERS = setOf("build", "node_modules")
private val BUILD_SCRIPTS = setOf("build.gradle.kts", "build.gradle", "settings.gradle.kts", "settings.gradle")
