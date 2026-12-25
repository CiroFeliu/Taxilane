package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeLauncherFiles
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.FakeUserPath
import dev.taxilane.domain.model.CheckState
import dev.taxilane.domain.model.CommandLineToolState
import dev.taxilane.domain.model.HooksInstallState
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.InstallationCheck
import dev.taxilane.domain.model.InstallationFinding
import dev.taxilane.infrastructure.SystemHostEnvironment
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CommandLineToolTest {

    private val files = FakeLauncherFiles()
    private val userPath = FakeUserPath()

    private fun unix(
        launcher: String? = "/Applications/Taxilane.app/Contents/MacOS/Taxilane",
        path: List<String> = listOf("/usr/bin", "/usr/local/bin"),
        found: String? = null,
        transition: String? = null,
        confirmedPath: List<String> = path,
    ) = CommandLineTool(
        os = HostOs.MACOS,
        appLauncher = launcher,
        home = "/home/dev",
        pathFolders = { path },
        userBinFolders = listOf("/opt/homebrew/bin", "/usr/local/bin", "/home/dev/.local/bin", "/home/dev/.cargo/bin"),
        findTaxilane = { found ?: files.links.keys.firstOrNull { it.endsWith("/taxilane") } },
        files = files,
        userPath = userPath,
        transitionCommand = transition,
        confirmedPathFolders = { confirmedPath },
    )

    private fun windows(
        launcher: String? = "C:\\Users\\dev\\AppData\\Local\\Taxilane\\Taxilane.exe",
        path: List<String> = listOf("C:\\Windows"),
        found: String? = null,
        transition: String? = null,
    ) = CommandLineTool(
        os = HostOs.WINDOWS,
        appLauncher = launcher,
        home = "C:\\Users\\dev",
        pathFolders = { path },
        userBinFolders = emptyList(),
        findTaxilane = { found },
        files = files,
        userPath = userPath,
        transitionCommand = transition,
    )

    private fun openedFromDock(found: String? = null): CommandLineTool {
        val shell = FakeShellCommandExecutor {
            FakeShellCommandExecutor.success(it, "__TAXILANE_PATH__/opt/homebrew/bin:/usr/bin:/bin__TAXILANE_PATH__")
        }
        val environment = SystemHostEnvironment(
            HostOs.MACOS,
            mapOf("PATH" to "/usr/bin:/bin:/usr/sbin:/sbin", "SHELL" to "/bin/zsh"),
            "/home/dev",
            shell,
        )
        return CommandLineTool(
            os = HostOs.MACOS,
            appLauncher = "/Applications/Taxilane.app/Contents/MacOS/Taxilane",
            home = "/home/dev",
            pathFolders = { environment.path.folders },
            userBinFolders = listOf("/opt/homebrew/bin", "/usr/local/bin", "/home/dev/.local/bin", "/home/dev/.cargo/bin"),
            findTaxilane = { found },
            files = files,
            userPath = userPath,
        )
    }

    @Test
    fun `is available from the Dock when the login shell PATH has the Homebrew taxilane`() = runTest {
        val status = openedFromDock(found = "/opt/homebrew/bin/taxilane").status()

        assertEquals(CommandLineToolState.AVAILABLE, status.state)
        assertTrue(status.usableByHooks)
    }

    @Test
    fun `installs from the Dock into a writable folder on the login shell PATH`() = runTest {
        files.writable += setOf("/opt/homebrew/bin", "/home/dev/.local/bin")

        val installed = openedFromDock().install().getOrThrow()

        assertEquals("/opt/homebrew/bin/taxilane", installed.launcher)
        assertTrue(installed.folderOnPath)
    }

    @Test
    fun `is missing when nothing provides taxilane`() = runTest {
        val status = unix().status()

        assertEquals(CommandLineToolState.MISSING, status.state)
        assertTrue(status.canInstall)
        assertFalse(status.usableByHooks)
    }

    @Test
    fun `is available when taxilane is on PATH, whoever installed it`() = runTest {
        val status = unix(found = "/usr/local/bin/taxilane").status()

        assertEquals(CommandLineToolState.AVAILABLE, status.state)
        assertTrue(status.usableByHooks)
    }

    @Test
    fun `is installed but not on PATH when its folder isn't on PATH`() = runTest {
        val status = unix(found = "/home/dev/.local/bin/taxilane").status()

        assertEquals(CommandLineToolState.INSTALLED_NOT_ON_PATH, status.state)
        assertEquals("/home/dev/.local/bin", status.folder)
        assertFalse(status.usableByHooks)
    }

    @Test
    fun `is broken when the link it created points at an app that is gone`() = runTest {
        files.links["/usr/local/bin/taxilane"] = "/Applications/Taxilane.app/Contents/MacOS/Taxilane"

        assertEquals(CommandLineToolState.BROKEN, unix().status().state)
    }

    @Test
    fun `installs a link in a writable folder already on PATH`() = runTest {
        files.writable += setOf("/usr/local/bin", "/home/dev/.local/bin")

        val installed = unix().install().getOrThrow()

        assertEquals("/usr/local/bin/taxilane", installed.launcher)
        assertEquals("/Applications/Taxilane.app/Contents/MacOS/Taxilane", files.links["/usr/local/bin/taxilane"])
        assertTrue(installed.folderOnPath)
    }

    @Test
    fun `falls back to the local bin folder when no folder on PATH is writable`() = runTest {
        val installed = unix().install().getOrThrow()

        assertEquals("/home/dev/.local/bin/taxilane", installed.launcher)
        assertFalse(installed.folderOnPath)
    }

    @Test
    fun `installing twice leaves a single link`() = runTest {
        files.writable += "/usr/local/bin"
        files.others += "/Applications/Taxilane.app/Contents/MacOS/Taxilane"
        val tool = unix()

        tool.install().getOrThrow()
        tool.install().getOrThrow()

        assertEquals(listOf("/usr/local/bin/taxilane"), files.links.keys.toList())
    }

    @Test
    fun `never overwrites a taxilane it did not create`() = runTest {
        files.writable += "/usr/local/bin"
        files.others += "/usr/local/bin/taxilane"

        val error = unix().install().exceptionOrNull()

        assertIs<CommandLineToolError.ForeignFile>(error)
    }

    @Test
    fun `reports the path it could not write`() = runTest {
        files.writable += "/usr/local/bin"
        files.failWrites = true

        val error = unix().install().exceptionOrNull()

        assertIs<CommandLineToolError.WriteFailed>(error)
        assertEquals("/usr/local/bin/taxilane", error.path)
    }

    @Test
    fun `cannot install from a build that is not an installed app`() = runTest {
        val tool = unix(launcher = null)

        assertFalse(tool.status().canInstall)
        assertIs<CommandLineToolError.NotPackaged>(tool.install().exceptionOrNull())
    }

    @Test
    fun `writes a Windows script that runs the bundled runtime and adds its folder to the user PATH`() = runTest {
        val installed = windows().install().getOrThrow()

        val body = files.texts["C:\\Users\\dev\\.taxilane\\bin\\taxilane.cmd"]
        assertEquals(
            "@goto #_undefined_# 2>NUL || title %COMSPEC% & \"C:\\Users\\dev\\AppData\\Local\\Taxilane\\runtime\\bin\\java.exe\" -cp \"C:\\Users\\dev\\AppData\\Local\\Taxilane\\app\\*\" dev.taxilane.MainKt %*\r\n",
            body,
        )
        assertEquals(listOf("C:\\Users\\dev\\.taxilane\\bin"), userPath.entries)
        assertTrue(installed.restartNeeded)
    }

    @Test
    fun `writes a shell script next to the Windows one, for the hooks Claude Code runs in Git Bash`() = runTest {
        windows(launcher = "C:\\Users\\O'Neil ${'$'}1\\Taxilane\\Taxilane.exe").install().getOrThrow()

        assertEquals(
            "#!/bin/sh\nexec 'C:/Users/O'\\''Neil ${'$'}1/Taxilane/runtime/bin/java.exe' -cp 'C:/Users/O'\\''Neil ${'$'}1/Taxilane/app/*' dev.taxilane.MainKt \"$@\"\n",
            files.texts["C:\\Users\\dev\\.taxilane\\bin\\taxilane"],
        )
    }

    @Test
    fun `a Windows script without its shell script is incomplete until it is installed again`() = runTest {
        files.others += "C:\\Users\\dev\\AppData\\Local\\Taxilane\\runtime\\bin\\java.exe"
        windows().install().getOrThrow()
        files.texts.remove("C:\\Users\\dev\\.taxilane\\bin\\taxilane")

        assertEquals(CommandLineToolState.INCOMPLETE, windows().status().state)
        assertFalse(windows().status().usableByHooks)

        windows().install().getOrThrow()

        assertTrue(windows().status().usableByHooks)
    }

    @Test
    fun `a Windows script from before the shell script isn't reported as pointing to an app that is gone`() = runTest {
        files.others += "C:\\Program Files\\Taxilane\\runtime\\bin\\java.exe"
        files.texts["C:\\Users\\dev\\.taxilane\\bin\\taxilane.cmd"] =
            "@\"C:\\Program Files\\Taxilane\\runtime\\bin\\java.exe\" -cp \"C:\\Program Files\\Taxilane\\app\\*\" dev.taxilane.MainKt %*\r\n"

        val hooks = InstallationFinding.Hooks("/home/dev/.claude/settings.json", HooksInstallState.INSTALLED, taxilane = windows().status().state)

        assertEquals("Claude Code hooks run 'taxilane', which is incomplete", InstallationReportText.summary(InstallationCheck(CheckState.FAILED, hooks)))
    }

    @Test
    fun `the hooks can use another taxilane on the PATH while the app's launcher needs repair`() = runTest {
        files.others += "C:\\Users\\dev\\AppData\\Local\\Taxilane\\runtime\\bin\\java.exe"
        windows().install().getOrThrow()
        files.texts.remove("C:\\Users\\dev\\.taxilane\\bin\\taxilane")
        val path = listOf("C:\\Users\\dev\\.taxilane\\bin", "C:\\Users\\dev\\scoop\\shims")

        files.others += "C:\\Users\\dev\\scoop\\shims\\taxilane.cmd"
        assertFalse(windows(path = path).status().usableByHooks)

        files.others += "C:\\Users\\dev\\scoop\\shims\\taxilane"
        val status = windows(path = path).status()

        assertEquals(CommandLineToolState.INCOMPLETE, status.state)
        assertTrue(status.usableByHooks)
    }

    @Test
    fun `the hooks can use another taxilane on the PATH while the app's link is broken`() = runTest {
        files.links["/usr/local/bin/taxilane"] = "/Applications/Taxilane.app/Contents/MacOS/Taxilane"
        assertFalse(unix().status().usableByHooks)

        files.others += "/usr/bin/taxilane"

        assertEquals(CommandLineToolState.BROKEN, unix().status().state)
        assertTrue(unix().status().usableByHooks)
    }

    @Test
    fun `a shell script that runs another install than the Windows script is incomplete`() = runTest {
        files.others += "C:\\Users\\dev\\AppData\\Local\\Taxilane\\runtime\\bin\\java.exe"
        windows().install().getOrThrow()
        files.texts["C:\\Users\\dev\\.taxilane\\bin\\taxilane"] = "exec 'C:/Old/runtime/bin/java.exe' dev.taxilane.MainKt"

        assertEquals(CommandLineToolState.INCOMPLETE, windows().status().state)
    }

    @Test
    fun `a shell script left without its Windows script is incomplete and can be removed`() = runTest {
        val script = "C:\\Users\\dev\\.taxilane\\bin\\taxilane"
        windows().install().getOrThrow()
        files.texts.remove("$script.cmd")

        val status = windows(found = script).status()

        assertEquals(CommandLineToolState.INCOMPLETE, status.state)
        assertEquals(script, status.launcher)
        assertTrue(status.installedByApp)

        windows().remove().getOrThrow()

        assertTrue(files.texts.isEmpty())
        assertTrue(userPath.entries.isEmpty())
    }

    @Test
    fun `is missing on Windows when nothing provides taxilane`() = runTest {
        val status = windows().status()

        assertEquals(CommandLineToolState.MISSING, status.state)
        assertFalse(status.installedByApp)
    }

    @Test
    fun `a Windows script the user wrote over the app's one is theirs, and removing keeps it on the PATH`() = runTest {
        val script = "C:\\Users\\dev\\.taxilane\\bin\\taxilane"
        windows().install().getOrThrow()
        files.texts["$script.cmd"] = "@echo mine"

        val status = windows(found = "$script.cmd").status()

        assertTrue(status.usableByHooks)
        assertFalse(status.installedByApp)

        windows().remove().getOrThrow()

        assertEquals("@echo mine", files.texts["$script.cmd"])
        assertEquals(listOf("C:\\Users\\dev\\.taxilane\\bin"), userPath.entries)
    }

    @Test
    fun `a shell script the user wrote on Windows is kept and usable`() = runTest {
        val script = "C:\\Users\\dev\\.taxilane\\bin\\taxilane"
        files.others += "C:\\Users\\dev\\AppData\\Local\\Taxilane\\runtime\\bin\\java.exe"
        files.texts[script] = "taxilane.cmd \"$@\""

        windows().install().getOrThrow()

        assertEquals("taxilane.cmd \"$@\"", files.texts[script])
        assertTrue(windows().status().usableByHooks)

        windows().remove().getOrThrow()

        assertEquals(setOf(script), files.texts.keys)
    }

    @Test
    fun `installing on Windows twice adds the folder to PATH once`() = runTest {
        val tool = windows()

        tool.install().getOrThrow()
        tool.install().getOrThrow()

        assertEquals(1, userPath.entries.size)
    }

    @Test
    fun `Windows script is usable by the hooks once its folder is in the user PATH`() = runTest {
        windows().install().getOrThrow()
        files.others += "C:\\Users\\dev\\AppData\\Local\\Taxilane\\runtime\\bin\\java.exe"

        val status = windows().status()

        assertEquals(CommandLineToolState.INSTALLED_NOT_ON_PATH, status.state)
        assertTrue(status.restartNeeded)
        assertTrue(status.usableByHooks)
    }

    @Test
    fun `Windows script is available once the running PATH has its folder`() = runTest {
        windows().install().getOrThrow()
        files.others += "C:\\Users\\dev\\AppData\\Local\\Taxilane\\runtime\\bin\\java.exe"

        val status = windows(path = listOf("C:\\Windows", "c:\\users\\dev\\.taxilane\\bin\\")).status()

        assertEquals(CommandLineToolState.AVAILABLE, status.state)
    }

    @Test
    fun `a Windows script written by an earlier version still names its runtime`() = runTest {
        val java = "C:\\Users\\dev\\AppData\\Local\\Taxilane\\runtime\\bin\\java.exe"
        files.others += java
        windows().install().getOrThrow()
        files.texts["C:\\Users\\dev\\.taxilane\\bin\\taxilane.cmd"] = "@\"$java\" -cp \"app\" dev.taxilane.MainKt %*\r\n"

        assertTrue(windows().status().usableByHooks)
    }

    @Test
    fun `Windows script is broken when the runtime it points at is gone`() = runTest {
        windows().install().getOrThrow()

        assertEquals(CommandLineToolState.BROKEN, windows().status().state)
    }

    @Test
    fun `does not overwrite a Windows script it did not write`() = runTest {
        files.texts["C:\\Users\\dev\\.taxilane\\bin\\taxilane.cmd"] = "@echo hi"

        assertIs<CommandLineToolError.ForeignFile>(windows().install().exceptionOrNull())
    }

    @Test
    fun `removes the Windows script and its PATH entry`() = runTest {
        val tool = windows()
        tool.install().getOrThrow()

        tool.remove().getOrThrow()

        assertTrue(files.texts.isEmpty())
        assertTrue(userPath.entries.isEmpty())
    }

    @Test
    fun `removing leaves a taxilane from another install method untouched`() = runTest {
        files.others += "/opt/homebrew/bin/taxilane"

        unix().remove().getOrThrow()

        assertTrue("/opt/homebrew/bin/taxilane" in files.others)
    }

    @Test
    fun `removes the link it created`() = runTest {
        files.links["/home/dev/.local/bin/taxilane"] = "/opt/taxilane/bin/Taxilane"

        unix().remove().getOrThrow()

        assertTrue(files.links.isEmpty())
    }

    @Test
    fun `reports the Windows script it could not write`() = runTest {
        files.failWrites = true

        val error = windows().install().exceptionOrNull()

        assertIs<CommandLineToolError.WriteFailed>(error)
        assertEquals("C:\\Users\\dev\\.taxilane\\bin\\taxilane.cmd", error.path)
    }

    @Test
    fun `reports the link it could not remove`() = runTest {
        files.links["/home/dev/.local/bin/taxilane"] = "/opt/taxilane/bin/Taxilane"
        files.failWrites = true

        val error = unix().remove().exceptionOrNull()

        assertIs<CommandLineToolError.WriteFailed>(error)
        assertEquals("/home/dev/.local/bin/taxilane", error.path)
    }
    @Test
    fun `a Windows script that can't be read isn't Taxilane's`() = runTest {
        files.others += "C:\\Users\\dev\\.taxilane\\bin\\taxilane.cmd"

        assertIs<CommandLineToolError.ForeignFile>(windows().install().exceptionOrNull())
        assertEquals(CommandLineToolState.MISSING, windows().status().state)
    }

    @Test
    fun `a Windows script that doesn't name its runtime is incomplete`() = runTest {
        files.texts["C:\\Users\\dev\\.taxilane\\bin\\taxilane.cmd"] = "@echo dev.taxilane.MainKt"

        assertEquals(CommandLineToolState.INCOMPLETE, windows().status().state)
    }
    @Test
    fun `scripts and links that aren't Taxilane's are found but not owned`() = runTest {
        files.texts["C:\\Users\\dev\\.taxilane\\bin\\taxilane.cmd"] = "@echo hi"
        files.links["/usr/local/bin/taxilane"] = "/opt/tools/taxilane/bin/taxilane"
        files.writable += "/usr/local/bin"

        assertEquals(CommandLineToolState.MISSING, windows().status().state)
        assertEquals(false, unix(found = "/usr/local/bin/taxilane").status().installedByApp)
        assertIs<CommandLineToolError.ForeignFile>(unix().install().exceptionOrNull())
        unix().remove().getOrThrow()
        assertEquals("/opt/tools/taxilane/bin/taxilane", files.links["/usr/local/bin/taxilane"])
    }

    @Test
    fun `the shogun link keeps working when the taxilane link can't be created`() = runTest {
        val legacyTarget = "/Applications/ShogunAi.app/Contents/MacOS/ShogunAi"
        files.links["/usr/local/bin/shogun"] = legacyTarget
        files.others += "/usr/local/bin/taxilane"
        files.writable += "/usr/local/bin"
        val transition = "/Applications/Taxilane.app/Contents/app/resources/shogun"

        assertIs<CommandLineToolError.ForeignFile>(unix(transition = transition).replaceLegacyLauncher().exceptionOrNull())
        assertIs<CommandLineToolError.NotPackaged>(unix(launcher = null, transition = transition).replaceLegacyLauncher().exceptionOrNull())

        assertEquals(legacyTarget, files.links["/usr/local/bin/shogun"])
    }

    @Test
    fun `the Windows launcher is no longer legacy right after it was replaced, with the old PATH still in the process`() = runTest {
        userPath.entries += "C:\\Users\\dev\\.shogunai\\bin"
        val tool = windows(path = listOf("C:\\Windows", "C:\\Users\\dev\\.shogunai\\bin"))

        tool.replaceLegacyLauncher().getOrThrow()

        assertNull(tool.legacyLauncher())
    }

    @Test
    fun `the shogun link ShogunAi created is turned into the transition command next to a taxilane link`() = runTest {
        files.links["/usr/local/bin/shogun"] = "/Applications/ShogunAi.app/Contents/MacOS/ShogunAi"
        files.writable += "/usr/local/bin"
        val transition = "/Applications/Taxilane.app/Contents/app/resources/shogun"
        val tool = unix(transition = transition)

        assertEquals("/usr/local/bin/shogun", tool.legacyLauncher())
        tool.replaceLegacyLauncher().getOrThrow()

        assertEquals(transition, files.links["/usr/local/bin/shogun"])
        assertTrue(transition in files.executables)
        assertEquals("/Applications/Taxilane.app/Contents/MacOS/Taxilane", files.links["/usr/local/bin/taxilane"])
        assertNull(tool.legacyLauncher())
    }

    @Test
    fun `the shogun link is kept when the new taxilane link isn't on the PATH`() = runTest {
        val legacyTarget = "/Applications/ShogunAi.app/Contents/MacOS/ShogunAi"
        files.links["/usr/local/bin/shogun"] = legacyTarget
        val transition = "/Applications/Taxilane.app/Contents/app/resources/shogun"

        val error = unix(transition = transition).replaceLegacyLauncher().exceptionOrNull()

        assertIs<CommandLineToolError.FolderNotOnPath>(error)
        assertEquals("/home/dev/.local/bin", error.folder)
        assertTrue(error.message.orEmpty().contains("/home/dev/.local/bin"))
        assertEquals(legacyTarget, files.links["/usr/local/bin/shogun"])
        assertEquals("/Applications/Taxilane.app/Contents/MacOS/Taxilane", files.links["/home/dev/.local/bin/taxilane"])
    }

    @Test
    fun `a folder only guessed to be on the PATH doesn't count for replacing the shogun link`() = runTest {
        val legacyTarget = "/Applications/ShogunAi.app/Contents/MacOS/ShogunAi"
        files.links["/usr/local/bin/shogun"] = legacyTarget
        files.writable += "/home/dev/.local/bin"
        val guessedPath = listOf("/usr/bin", "/usr/local/bin", "/home/dev/.local/bin")

        val error = unix(path = guessedPath, confirmedPath = listOf("/usr/bin", "/usr/local/bin")).replaceLegacyLauncher().exceptionOrNull()

        assertIs<CommandLineToolError.FolderNotOnPath>(error)
        assertEquals(legacyTarget, files.links["/usr/local/bin/shogun"])
    }

    @Test
    fun `replacing prefers a writable folder confirmed on the PATH over a guessed one`() = runTest {
        files.links["/usr/local/bin/shogun"] = "/Applications/ShogunAi.app/Contents/MacOS/ShogunAi"
        files.writable += listOf("/home/dev/.local/bin", "/home/dev/.cargo/bin")
        val guessedPath = listOf("/usr/bin", "/usr/local/bin", "/home/dev/.local/bin", "/home/dev/.cargo/bin")

        val tool = unix(path = guessedPath, confirmedPath = listOf("/usr/bin", "/usr/local/bin", "/home/dev/.cargo/bin"))
        val installation = tool.replaceLegacyLauncher().getOrThrow()

        assertEquals("/home/dev/.cargo/bin/taxilane", installation.launcher)
        assertNull(files.links["/usr/local/bin/shogun"])
    }

    @Test
    fun `a shogun link off the PATH is replaced even when taxilane isn't on the PATH`() = runTest {
        files.links["/home/dev/.local/bin/shogun"] = "/opt/shogunai/bin/ShogunAi"

        unix(launcher = "/opt/taxilane/bin/Taxilane").replaceLegacyLauncher().getOrThrow()

        assertNull(files.links["/home/dev/.local/bin/shogun"])
        assertEquals("/opt/taxilane/bin/Taxilane", files.links["/home/dev/.local/bin/taxilane"])
    }

    @Test
    fun `a shogun link that isn't ShogunAi's or the transition command isn't legacy`() = runTest {
        files.links["/usr/local/bin/shogun"] = "/opt/other/runner"

        assertNull(unix().legacyLauncher())
    }

    @Test
    fun `on Linux without the transition command the old link is only removed`() = runTest {
        files.links["/home/dev/.local/bin/shogun"] = "/opt/shogunai/bin/ShogunAi"

        unix(launcher = "/opt/taxilane/bin/Taxilane", path = listOf("/usr/bin", "/home/dev/.local/bin")).replaceLegacyLauncher().getOrThrow()

        assertNull(files.links["/home/dev/.local/bin/shogun"])
        assertEquals("/opt/taxilane/bin/Taxilane", files.links["/home/dev/.local/bin/taxilane"])
    }

    @Test
    fun `the Windows PATH entry of ShogunAi is replaced by the new folder with both commands`() = runTest {
        userPath.entries += "C:\\Users\\dev\\.shogunai\\bin"
        val transition = "C:\\Users\\dev\\AppData\\Local\\Taxilane\\app\\resources\\shogun.cmd"
        files.texts[transition] = "@echo transition"
        val tool = windows(path = listOf("C:\\Windows", "C:\\Users\\dev\\.shogunai\\bin\\"), transition = transition)

        assertEquals("C:\\Users\\dev\\.shogunai\\bin", tool.legacyLauncher())
        tool.replaceLegacyLauncher().getOrThrow()

        assertEquals(listOf("C:\\Users\\dev\\.taxilane\\bin"), userPath.entries)
        assertEquals("@echo transition", files.texts["C:\\Users\\dev\\.taxilane\\bin\\shogun.cmd"])
        assertTrue(files.texts.getValue("C:\\Users\\dev\\.taxilane\\bin\\taxilane.cmd").contains("dev.taxilane.MainKt"))
    }

    @Test
    fun `a ShogunAi shim moved with the user folder is legacy and removed without a transition command`() = runTest {
        val shim = "C:\\Users\\dev\\.taxilane\\bin\\shogun.cmd"
        files.texts[shim] = "@java -cp app app.luxion.shogunai.MainKt %*"

        assertEquals(shim, windows().legacyLauncher())
        windows().replaceLegacyLauncher().getOrThrow()

        assertNull(files.texts[shim])
        assertNull(windows().legacyLauncher())
    }

    @Test
    fun `replacing without an app to link fails and leaves Windows as it was`() = runTest {
        userPath.entries += "C:\\Users\\dev\\.shogunai\\bin"

        assertIs<CommandLineToolError.NotPackaged>(windows(launcher = null).replaceLegacyLauncher().exceptionOrNull())
        assertEquals(listOf("C:\\Users\\dev\\.shogunai\\bin"), userPath.entries)
    }

    @Test
    fun `replacing on Windows needs a restart until the process sees the new folder`() = runTest {
        userPath.entries += "C:\\Users\\dev\\.shogunai\\bin"

        assertTrue(windows().replaceLegacyLauncher().getOrThrow().restartNeeded)
        assertFalse(windows(path = listOf("C:\\Windows", "C:\\Users\\dev\\.taxilane\\bin")).replaceLegacyLauncher().getOrThrow().restartNeeded)
    }

    @Test
    fun `replacing on macOS with taxilane on the PATH needs no restart`() = runTest {
        files.writable += "/usr/local/bin"

        val installation = unix().replaceLegacyLauncher().getOrThrow()

        assertFalse(installation.restartNeeded)
        assertEquals("/usr/local/bin/taxilane", installation.launcher)
    }

    @Test
    fun `replacing on a Windows machine without leftovers only installs taxilane`() = runTest {
        windows().replaceLegacyLauncher().getOrThrow()

        assertEquals(setOf("C:\\Users\\dev\\.taxilane\\bin\\taxilane.cmd", "C:\\Users\\dev\\.taxilane\\bin\\taxilane"), files.texts.keys)
    }

    @Test
    fun `the transition shogun command already in place isn't legacy`() = runTest {
        files.texts["C:\\Users\\dev\\.taxilane\\bin\\shogun.cmd"] = "@echo transition"

        assertNull(windows().legacyLauncher())
    }

    @Test
    fun `built for the host, it checks guessed folders apart and links the transition command from the resources`() = runTest {
        files.links["/usr/local/bin/shogun"] = "/Applications/ShogunAi.app/Contents/MacOS/ShogunAi"
        files.writable += "/home/dev/.local/bin"
        val environment = SystemHostEnvironment(HostOs.MACOS, mapOf("PATH" to "/usr/bin:/usr/local/bin"), "/home/dev", loginShell = null)
        val tool = CommandLineTool.forHost(
            environment,
            AppPackage("/Applications/Taxilane.app/Contents/MacOS/Taxilane", "/Applications/Taxilane.app/Contents/app/resources"),
            findExecutable = { "/usr/bin/$it" },
            files = files,
            userPath = userPath,
        )

        assertEquals("/usr/bin/taxilane", tool.status().launcher)
        assertIs<CommandLineToolError.FolderNotOnPath>(tool.replaceLegacyLauncher().exceptionOrNull())

        files.writable += "/usr/local/bin"
        tool.replaceLegacyLauncher().getOrThrow()
        assertEquals("/Applications/Taxilane.app/Contents/app/resources/shogun", files.links["/usr/local/bin/shogun"])
    }

    @Test
    fun `built for a Windows host without resources, it has no transition command`() = runTest {
        val shim = "C:\\Users\\dev\\.taxilane\\bin\\shogun.cmd"
        files.texts[shim] = "@java -cp app app.luxion.shogunai.MainKt %*"
        val environment = SystemHostEnvironment(HostOs.WINDOWS, mapOf("PATH" to "C:\\Windows"), "C:\\Users\\dev", loginShell = null)
        val tool = CommandLineTool.forHost(environment, AppPackage("C:\\Taxilane\\Taxilane.exe"), { null }, files, userPath)

        assertTrue(tool.replaceLegacyLauncher().getOrThrow().restartNeeded)
        assertNull(files.texts[shim])
    }

    @Test
    fun `built for a Windows host with resources, it writes the transition shim`() = runTest {
        files.texts["C:\\Taxilane\\app\\resources\\shogun.cmd"] = "@echo transition"
        val environment = SystemHostEnvironment(HostOs.WINDOWS, mapOf("PATH" to "C:\\Windows"), "C:\\Users\\dev", loginShell = null)
        val tool = CommandLineTool.forHost(environment, AppPackage("C:\\Taxilane\\Taxilane.exe", "C:\\Taxilane\\app\\resources"), { null }, files, userPath)

        tool.replaceLegacyLauncher().getOrThrow()

        assertEquals("@echo transition", files.texts["C:\\Users\\dev\\.taxilane\\bin\\shogun.cmd"])
    }
}
