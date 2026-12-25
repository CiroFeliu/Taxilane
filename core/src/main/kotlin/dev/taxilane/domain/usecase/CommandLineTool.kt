package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.HostEnvironment
import dev.taxilane.domain.io.LauncherFiles
import dev.taxilane.domain.io.UserPathEntries
import dev.taxilane.domain.model.CommandLineToolState
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.LegacyNames
import dev.taxilane.domain.model.ShellQuoting
import dev.taxilane.domain.model.runSuspendCatching

data class CommandLineToolStatus(
    val state: CommandLineToolState,
    val launcher: String? = null,
    val folder: String? = null,
    val restartNeeded: Boolean = false,
    val canInstall: Boolean = false,
    val installedByApp: Boolean = false,
    val hooksFindAnother: Boolean = false,
) {
    val usableByHooks: Boolean
        get() = hooksFindAnother || state == CommandLineToolState.AVAILABLE || (state == CommandLineToolState.INSTALLED_NOT_ON_PATH && restartNeeded)
}

data class AppPackage(val launcher: String?, val resources: String? = null)

data class CommandLineToolInstallation(val launcher: String, val folder: String, val restartNeeded: Boolean, val folderOnPath: Boolean)

sealed class CommandLineToolError(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class NotPackaged : CommandLineToolError("This copy of Taxilane isn't an installed app, so it has no launcher to expose")
    class ForeignFile(val path: String) : CommandLineToolError("$path already exists and wasn't created by Taxilane")
    class WriteFailed(val path: String, cause: Throwable) : CommandLineToolError("Could not write $path: ${cause.message}", cause)
    class FolderNotOnPath(val folder: String) :
        CommandLineToolError("taxilane is installed in $folder, which isn't on the PATH, so the shogun command was kept. Add $folder to the PATH and migrate again")
}

class CommandLineTool(
    private val os: HostOs,
    private val appLauncher: String?,
    private val home: String,
    private val pathFolders: () -> List<String>,
    private val userBinFolders: List<String>,
    private val findTaxilane: () -> String?,
    private val files: LauncherFiles,
    private val userPath: UserPathEntries,
    private val transitionCommand: String? = null,
    private val confirmedPathFolders: () -> List<String> = pathFolders,
) {
    private val separator = if (os == HostOs.WINDOWS) "\\" else "/"
    private val windowsFolder = "$home\\.taxilane\\bin"
    private val windowsShellScript = "$windowsFolder\\taxilane"
    private val windowsScripts = listOf("$windowsFolder\\taxilane.cmd", windowsShellScript)
    private val legacyWindowsFolder = "$home\\${LegacyNames.USER_FOLDER}\\bin"
    private var legacyPathEntryRemoved = false

    suspend fun status(): CommandLineToolStatus {
        val canInstall = appLauncher != null
        val owned = ownedLauncher()
        val failure = owned?.let(::failureOf)
        if (owned != null && failure != null) {
            val folder = folderOf(owned.path)
            return CommandLineToolStatus(failure, owned.path, folder, canInstall = canInstall, installedByApp = true, hooksFindAnother = hooksFindTaxilaneOutside(folder))
        }
        val found = if (owned != null) owned.path else findTaxilane()
        if (found == null) return CommandLineToolStatus(CommandLineToolState.MISSING, canInstall = canInstall)
        val folder = folderOf(found)
        if (isOnPath(folder)) return CommandLineToolStatus(CommandLineToolState.AVAILABLE, found, folder, canInstall = canInstall, installedByApp = owned != null)
        val restartNeeded = os == HostOs.WINDOWS && userPath.contains(folder)
        return CommandLineToolStatus(CommandLineToolState.INSTALLED_NOT_ON_PATH, found, folder, restartNeeded, canInstall, installedByApp = owned != null)
    }

    suspend fun install(): Result<CommandLineToolInstallation> = runSuspendCatching {
        val launcher = appLauncher ?: throw CommandLineToolError.NotPackaged()
        if (os == HostOs.WINDOWS) installShim(launcher) else installLink(launcher)
    }

    suspend fun remove(): Result<Unit> = runSuspendCatching {
        val owned = ownedLauncher() ?: return@runSuspendCatching
        if (os == HostOs.WINDOWS) windowsScripts.filter(::isOwnScript).forEach(::delete) else delete(owned.path)
        if (os == HostOs.WINDOWS) userPath.remove(folderOf(owned.path))
    }

    fun legacyLauncher(): String? =
        if (os == HostOs.WINDOWS) legacyWindowsLauncher() else legacyLinks().firstOrNull()

    suspend fun replaceLegacyLauncher(): Result<CommandLineToolInstallation> = runSuspendCatching {
        val installation = install().getOrThrow()
        if (os == HostOs.WINDOWS) {
            val shim = "$windowsFolder\\${LegacyNames.COMMAND}.cmd"
            val transition = transitionCommand?.let(files::readText)
            if (transition != null) files.writeText(shim, transition) else if (legacyWindowsLauncher() == shim) files.delete(shim)
            userPath.remove(legacyWindowsFolder)
            legacyPathEntryRemoved = true
            installation.copy(restartNeeded = !installation.folderOnPath)
        } else {
            val links = legacyLinks()
            val reachable = isConfirmedOnPath(installation.folder)
            if (!reachable && links.any { isConfirmedOnPath(folderOf(it)) }) throw CommandLineToolError.FolderNotOnPath(installation.folder)
            replaceLegacyLinks(links)
            installation.copy(folderOnPath = reachable)
        }
    }

    private fun replaceLegacyLinks(links: List<String>) {
        links.forEach { link ->
            files.delete(link)
            transitionCommand?.let {
                files.makeExecutable(it)
                files.createLink(it, link)
            }
        }
    }

    private fun legacyWindowsLauncher(): String? {
        val shim = "$windowsFolder\\${LegacyNames.COMMAND}.cmd"
        return when {
            !legacyPathEntryRemoved && isOnPath(legacyWindowsFolder) -> legacyWindowsFolder
            files.readText(shim)?.contains(LegacyNames.WINDOWS_SHIM_MARKER) == true -> shim
            else -> null
        }
    }

    private fun legacyLinks(): List<String> =
        (linkFolders() + "$home/.local/bin").distinct().map { "$it/${LegacyNames.COMMAND}" }.filter { link ->
            files.linkTarget(link)?.let { it.substringAfterLast('/').startsWith(LegacyNames.MAC_APP_LAUNCHER, ignoreCase = true) } == true
        }

    private fun installLink(launcher: String): CommandLineToolInstallation {
        val writable = linkFolders().filter(files::isWritableFolder)
        val folder = writable.firstOrNull(::isConfirmedOnPath) ?: writable.firstOrNull(::isOnPath) ?: "$home/.local/bin"
        val link = "$folder/taxilane"
        if (files.exists(link) || files.linkTarget(link) != null) {
            if (!isOwnLink(link)) throw CommandLineToolError.ForeignFile(link)
        }
        runSuspendCatching { files.createLink(launcher, link) }.getOrElse { throw CommandLineToolError.WriteFailed(link, it) }
        return CommandLineToolInstallation(link, folder, restartNeeded = false, folderOnPath = isOnPath(folder))
    }

    private suspend fun installShim(launcher: String): CommandLineToolInstallation {
        val shim = "$windowsFolder\\taxilane.cmd"
        val installFolder = launcher.substringBeforeLast('\\')
        if (isForeignScript(shim)) throw CommandLineToolError.ForeignFile(shim)
        val body = "@$LeaveScript \"$installFolder\\runtime\\bin\\java.exe\" -cp \"$installFolder\\app\\*\" $ShimMarker %*\r\n"
        write(shim, body)
        if (!isForeignScript(windowsShellScript)) write(windowsShellScript, shellScript(installFolder))
        if (!userPath.contains(windowsFolder)) userPath.add(windowsFolder)
        return CommandLineToolInstallation(shim, windowsFolder, restartNeeded = true, folderOnPath = isOnPath(windowsFolder))
    }

    private fun shellScript(installFolder: String): String {
        val java = shellPath("$installFolder\\runtime\\bin\\java.exe")
        val classPath = shellPath("$installFolder\\app\\*")
        return "#!/bin/sh\nexec $java -cp $classPath $ShimMarker \"$@\"\n"
    }

    private fun shellPath(windowsPath: String): String = ShellQuoting.posix(windowsPath.replace('\\', '/'))

    private fun write(path: String, text: String) =
        runSuspendCatching { files.writeText(path, text) }.getOrElse { throw CommandLineToolError.WriteFailed(path, it) }

    private fun delete(path: String) =
        runSuspendCatching { files.delete(path) }.getOrElse { throw CommandLineToolError.WriteFailed(path, it) }

    private fun isOwnScript(path: String): Boolean = files.readText(path)?.contains(ShimMarker) == true

    private fun isForeignScript(path: String): Boolean = files.exists(path) && !isOwnScript(path)

    private fun failureOf(owned: OwnedLauncher): CommandLineToolState? = when {
        owned.target == null -> CommandLineToolState.INCOMPLETE
        !files.exists(owned.target) -> CommandLineToolState.BROKEN
        os == HostOs.WINDOWS && !shellScriptRuns(owned.target) -> CommandLineToolState.INCOMPLETE
        else -> null
    }

    private fun hooksFindTaxilaneOutside(folder: String): Boolean {
        val names = if (os == HostOs.WINDOWS) listOf("taxilane", "taxilane.exe") else listOf("taxilane")
        return pathFolders().filter { normalize(it) != normalize(folder) }
            .any { other -> names.any { files.exists("${other.trimEnd('/', '\\')}$separator$it") } }
    }

    private fun shellScriptRuns(java: String): Boolean =
        isForeignScript(windowsShellScript) || files.readText(windowsShellScript)?.contains(shellPath(java)) == true

    private fun linkFolders(): List<String> = userBinFolders

    private class OwnedLauncher(val path: String, val target: String?)

    private fun ownedLauncher(): OwnedLauncher? =
        if (os == HostOs.WINDOWS) ownedShim()
        else (linkFolders() + "$home/.local/bin").distinct().firstNotNullOfOrNull { ownedLink("$it/taxilane") }

    private fun ownedShim(): OwnedLauncher? {
        val shim = "$windowsFolder\\taxilane.cmd"
        val body = files.readText(shim)
        return when {
            isForeignScript(shim) -> null
            body != null -> OwnedLauncher(shim, windowsJava(body))
            isOwnScript(windowsShellScript) -> OwnedLauncher(windowsShellScript, target = null)
            else -> null
        }
    }

    private fun ownedLink(link: String): OwnedLauncher? {
        val target = files.linkTarget(link)?.takeIf { it.substringAfterLast('/') == AppLauncherName } ?: return null
        return OwnedLauncher(link, target)
    }

    private fun isOwnLink(link: String): Boolean = ownedLink(link) != null

    private fun windowsJava(body: String): String? = Regex("\"([^\"]+java\\.exe)\"").find(body)?.let { it.groupValues[1] }

    private fun isOnPath(folder: String): Boolean = isIn(pathFolders(), folder)

    private fun isConfirmedOnPath(folder: String): Boolean = isIn(confirmedPathFolders(), folder)

    private fun isIn(folders: List<String>, folder: String): Boolean {
        val wanted = normalize(folder)
        return folders.any { normalize(it) == wanted }
    }

    private fun normalize(folder: String): String {
        val trimmed = folder.trimEnd('/', '\\')
        return if (os == HostOs.WINDOWS) trimmed.replace('/', '\\').lowercase() else trimmed
    }

    private fun folderOf(path: String): String = path.substringBeforeLast(separator)

    companion object {
        private const val AppLauncherName = "Taxilane"
        private const val ShimMarker = "dev.taxilane.MainKt"
        private const val LeaveScript = "goto #_undefined_# 2>NUL || title %COMSPEC% &"

        fun forHost(
            environment: HostEnvironment,
            app: AppPackage,
            findExecutable: (String) -> String?,
            files: LauncherFiles,
            userPath: UserPathEntries,
        ) = CommandLineTool(
            os = environment.os,
            appLauncher = app.launcher,
            home = environment.home,
            pathFolders = { environment.path.folders },
            userBinFolders = environment.userBinFolders,
            findTaxilane = { findExecutable("taxilane") },
            files = files,
            userPath = userPath,
            transitionCommand = app.resources?.let { if (environment.os == HostOs.WINDOWS) "$it\\${LegacyNames.COMMAND}.cmd" else "$it/${LegacyNames.COMMAND}" },
            confirmedPathFolders = { environment.path.confirmed },
        )
    }
}
