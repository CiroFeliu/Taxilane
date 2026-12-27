package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeKmpTestWiring
import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.model.HooksInstallState
import dev.taxilane.domain.model.InstallChannel
import dev.taxilane.domain.model.LegacyLeftover
import dev.taxilane.domain.model.LegacyMigrationFailure
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MigrateLegacyLeftoversUseCaseTest {

    private val fixture = LegacyLeftoversFixture()
    private val kmp = FakeKmpTestWiring()
    private val trashed = mutableListOf<String>()
    private var moveUserFolder: () -> Result<UserFolderMigration> = {
        fixture.files.delete("/home/dev/.shogunai")
        Result.success(UserFolderMigration.Moved("/home/dev/.shogunai", "/home/dev/.taxilane"))
    }
    private var restartNeeded = false
    private var replaceLauncher: suspend () -> Result<CommandLineToolInstallation> = {
        fixture.launcher = null
        Result.success(CommandLineToolInstallation("/usr/local/bin/taxilane", "/usr/local/bin", restartNeeded, folderOnPath = !restartNeeded))
    }
    private val registered = mutableListOf<String>()
    private val multirepoFolders = mutableListOf<String>()
    private var registryFailure: Exception? = null
    private var legacyAppRunning = false

    private val steps = LegacyMigrationSteps(
        moveUserFolder = { moveUserFolder() },
        replaceHerdrPlugin = {
            fixture.herdrPlugin = false
            Result.success(true)
        },
        replaceLauncher = { replaceLauncher() },
        moveToTrash = {
            trashed += it
            fixture.files.delete(it)
        },
        registeredRepositories = { registryFailure?.let { throw it } ?: registered },
        knownMultirepoFolders = { registryFailure?.let { throw it } ?: multirepoFolders },
        legacyAppRunning = { legacyAppRunning },
    )

    private val migrate = MigrateLegacyLeftoversUseCase(fixture.detect, fixture.files, fixture.hooks, kmp, steps)

    @Test
    fun `every leftover is cleaned and only the old package remains to the user`() = runTest {
        fixture.everything()
        fixture.files.writeText("${fixture.repository}/.shogunai.json", """{"ports":["PORT"]}""")

        val report = migrate(fixture.workingDirectory)

        assertEquals(emptyList(), report.failed)
        assertEquals(listOf(LegacyLeftover.Package(InstallChannel.LEGACY_HOMEBREW, "brew update && brew trust --cask cirofeliu/taxilane/taxilane && brew upgrade --cask shogunai")), report.remaining)
        assertEquals(10, report.cleaned.size)
        assertEquals(
            listOf("${fixture.repository}/.shogunai.json", "/home/dev/projects/.shogunai-multirepo.json"),
            report.renamedFiles,
        )
        assertEquals("""{"ports":["PORT"]}""", fixture.files.readText("${fixture.repository}/.taxilane.json"))
        assertTrue(fixture.files.exists("/home/dev/projects/.taxilane-multirepo.json"))
        assertFalse(fixture.files.exists("/home/dev/.shogunai"))
        assertEquals(1, kmp.installs)
        assertEquals(listOf("/Applications/ShogunAi.app"), trashed)
        assertFalse(fixture.hooks.hasLegacyHooks(fixture.userSettings))
    }

    @Test
    fun `repository hooks from an older ShogunAi release are brought up to date`() = runTest {
        fixture.legacyHooks(fixture.projectSettings)

        val report = migrate(fixture.workingDirectory)

        assertEquals(emptyList(), report.remaining)
        assertEquals(HooksInstallState.INSTALLED, fixture.hooks.status(fixture.projectSettings).getOrThrow().state)
        assertFalse(fixture.hooks.hasLegacyHooks(fixture.projectSettings))
    }

    @Test
    fun `the report names the written files and the removed legacy file`() = runTest {
        fixture.create("${fixture.repository}/.shogunai.json")
        fixture.legacyHooks(fixture.projectSettings)

        val report = migrate(fixture.workingDirectory)

        assertEquals(listOf("${fixture.repository}/.taxilane.json", fixture.projectSettings), report.changedFiles)
        assertEquals(listOf("${fixture.repository}/.shogunai.json"), report.removedFiles)
    }

    @Test
    fun `a new file already in place leaves only the removal to commit`() = runTest {
        fixture.create("${fixture.repository}/.shogunai.json")
        fixture.files.writeText("${fixture.repository}/.taxilane.json", "new")

        val report = migrate(fixture.workingDirectory)

        assertEquals(emptyList(), report.changedFiles)
        assertEquals(listOf("${fixture.repository}/.shogunai.json"), report.removedFiles)
    }

    @Test
    fun `user hooks are brought up to date but never listed to commit`() = runTest {
        fixture.legacyHooks(fixture.userSettings)

        val report = migrate(fixture.workingDirectory)

        assertEquals(HooksInstallState.INSTALLED, fixture.hooks.status(fixture.userSettings).getOrThrow().state)
        assertEquals(emptyList(), report.changedFiles)
        assertEquals(emptyList(), report.removedFiles)
    }

    @Test
    fun `at startup the user hooks are only renamed`() = runTest {
        fixture.legacyHooks(fixture.userSettings)

        migrate.replaceUserIntegrations()

        assertEquals(
            """{"hooks":{"Stop":[{"hooks":[{"type":"command","command":"taxilane hook stop"}]}]}}""",
            fixture.files.readText(fixture.userSettings),
        )
    }

    @Test
    fun `user hooks already renamed at startup are brought up to date by the migration`() = runTest {
        fixture.legacyHooks(fixture.userSettings)
        migrate.replaceUserIntegrations()

        migrate(fixture.workingDirectory)

        assertEquals(HooksInstallState.INSTALLED, fixture.hooks.status(fixture.userSettings).getOrThrow().state)
    }

    @Test
    fun `the machine's migration also brings user hooks renamed at startup up to date`() = runTest {
        fixture.legacyHooks(fixture.userSettings)
        migrate.replaceUserIntegrations()

        migrate.migrateMachine("/home/dev")

        assertEquals(HooksInstallState.INSTALLED, fixture.hooks.status(fixture.userSettings).getOrThrow().state)
    }

    @Test
    fun `missing or invalid user settings are left alone`() = runTest {
        migrate(fixture.workingDirectory)
        assertFalse(fixture.files.exists(fixture.userSettings))

        fixture.files.writeText(fixture.userSettings, "{")
        migrate(fixture.workingDirectory)
        assertEquals("{", fixture.files.readText(fixture.userSettings))
    }

    @Test
    fun `a legacy folder on its own is moved and a new file already in place wins`() = runTest {
        fixture.create("/home/dev/.shogunai", "${fixture.repository}/.shogunai.json")
        fixture.files.writeText("${fixture.repository}/.taxilane.json", "new")

        val report = migrate(fixture.repository)

        assertEquals(emptyList(), report.remaining)
        assertEquals("new", fixture.files.readText("${fixture.repository}/.taxilane.json"))
    }

    @Test
    fun `failures are reported with their reason and the rest is still cleaned`() = runTest {
        fixture.create("/home/dev/.shogunai", fixture.headlessInitScript)
        fixture.launcher = "/usr/local/bin/shogun"
        moveUserFolder = { Result.failure(IllegalStateException("ShogunAi is running")) }
        replaceLauncher = { Result.failure(IllegalStateException()) }

        val report = migrate(fixture.workingDirectory)

        assertEquals(
            listOf(
                LegacyMigrationFailure(LegacyLeftover.UserFolder("/home/dev/.shogunai", alongsideCurrent = false), "ShogunAi is running"),
                LegacyMigrationFailure(LegacyLeftover.Launcher("/usr/local/bin/shogun"), "IllegalStateException"),
            ),
            report.failed,
        )
        assertEquals(listOf<LegacyLeftover>(LegacyLeftover.InitScript(fixture.headlessInitScript)), report.cleaned)
        assertEquals(0, kmp.installs)
    }

    @Test
    fun `the report says a restart is needed when replacing the launcher needs one`() = runTest {
        fixture.launcher = "C:\\Users\\dev\\.shogunai\\bin"
        restartNeeded = true

        val report = migrate(fixture.workingDirectory)

        assertTrue(report.restartNeeded)
        assertEquals(listOf<LegacyLeftover>(LegacyLeftover.Launcher("C:\\Users\\dev\\.shogunai\\bin")), report.cleaned)
    }

    @Test
    fun `the report needs no restart when the launcher is replaced on the PATH or fails`() = runTest {
        fixture.launcher = "/usr/local/bin/shogun"
        assertFalse(migrate(fixture.workingDirectory).restartNeeded)

        fixture.launcher = "/usr/local/bin/shogun"
        replaceLauncher = { Result.failure(CommandLineToolError.FolderNotOnPath("/home/dev/.local/bin")) }
        val report = migrate(fixture.workingDirectory)

        assertFalse(report.restartNeeded)
        assertTrue(report.failed.single().reason.contains("/home/dev/.local/bin"))
    }

    @Test
    fun `other registered projects that still have the old file are listed`() = runTest {
        registered += listOf(fixture.repository, "/home/dev/projects/other-repo", "/home/dev/projects/clean-repo", "/home/dev/projects/third-repo")
        fixture.create("/home/dev/projects/other-repo/.shogunai.json", "/home/dev/projects/third-repo/.shogunai.json")

        assertEquals(listOf("/home/dev/projects/other-repo"), migrate("/home/dev/projects/third-repo").otherProjects)
        assertEquals(listOf("/home/dev/projects/other-repo", "/home/dev/projects/third-repo"), migrate(fixture.workingDirectory).otherProjects)
    }

    @Test
    fun `at startup only the user's integrations are replaced, never the repository's files or hooks`() = runTest {
        fixture.everything()
        fixture.herdrPlugin = true
        moveUserFolder = { error("not at startup") }

        assertEquals(emptyList(), migrate.replaceUserIntegrations())

        assertFalse(fixture.hooks.hasLegacyHooks(fixture.userSettings))
        assertTrue(fixture.hooks.hasLegacyHooks(fixture.projectSettings))
        assertTrue(fixture.files.exists("${fixture.repository}/.shogunai.json"))
        assertTrue(fixture.files.exists("/home/dev/.shogunai"))
        assertEquals(false, fixture.herdrPlugin)
        assertEquals(null, fixture.launcher)
        assertEquals(emptyList(), trashed)
    }

    @Test
    fun `the machine's migration also renames the old file of every registered project`() = runTest {
        registered += listOf(fixture.repository, "/home/dev/projects/other-repo")
        fixture.create("/home/dev/.shogunai", "/home/dev/projects/other-repo/.shogunai.json")

        assertEquals(
            listOf(
                LegacyLeftover.UserFolder("/home/dev/.shogunai", alongsideCurrent = false),
                LegacyLeftover.RepositoryConfig("/home/dev/projects/other-repo/.shogunai.json"),
            ),
            migrate.leftoversOfMachine("/home/dev"),
        )
        val report = migrate.migrateMachine("/home/dev")

        assertEquals(emptyList(), report.remaining)
        assertEquals(listOf("/home/dev/projects/other-repo/.shogunai.json"), report.renamedFiles)
        assertTrue(fixture.files.exists("/home/dev/projects/other-repo/.taxilane.json"))
    }

    @Test
    fun `the machine's migration reaches the hooks of registered projects and the old file of known multirepos`() = runTest {
        registered += fixture.repository
        multirepoFolders += listOf("/home/dev/group", "/home/dev/clean-group")
        fixture.create("/home/dev/group/.shogunai-multirepo.json")
        fixture.legacyHooks(fixture.projectSettings)

        assertEquals(
            listOf(
                LegacyLeftover.Hooks(ClaudeCodeHooks.projectSettings(fixture.repository)),
                LegacyLeftover.MultirepoDeclaration("/home/dev/group/.shogunai-multirepo.json"),
            ),
            migrate.leftoversOfMachine("/home/dev"),
        )
        val report = migrate.migrateMachine("/home/dev")

        assertEquals(emptyList(), report.remaining)
        assertEquals(emptyList(), report.failed)
        assertFalse(fixture.hooks.hasLegacyHooks(fixture.projectSettings))
        assertTrue(fixture.files.exists("/home/dev/group/.taxilane-multirepo.json"))
    }

    @Test
    fun `unreadable registries leave the machine's own leftovers and the report in place`() = runTest {
        registryFailure = IllegalStateException("projects.json is unreadable")
        fixture.create("/home/dev/.shogunai")

        assertEquals(
            listOf<LegacyLeftover>(LegacyLeftover.UserFolder("/home/dev/.shogunai", alongsideCurrent = false)),
            migrate.leftoversOfMachine("/home/dev"),
        )
        assertEquals(emptyList(), migrate(fixture.workingDirectory).otherProjects)
    }

    @Test
    fun `an old folder next to the new one is kept while ShogunAi is running`() = runTest {
        fixture.create("/home/dev/.shogunai", "/home/dev/.taxilane")
        legacyAppRunning = true

        val report = migrate(fixture.workingDirectory)

        assertEquals("ShogunAi is running and still uses /home/dev/.shogunai. Quit ShogunAi and try again.", report.failed.single().reason)
        assertTrue(fixture.files.exists("/home/dev/.shogunai"))

        legacyAppRunning = false
        assertEquals(emptyList(), migrate(fixture.workingDirectory).remaining)
    }

    @Test
    fun `an old file that can't be read is left in place and reported`() = runTest {
        fixture.create("${fixture.repository}/.shogunai.json")
        fixture.files.unreadableTexts += "${fixture.repository}/.shogunai.json"

        val report = migrate(fixture.repository)

        assertEquals("Could not read ${fixture.repository}/.shogunai.json", report.failed.single().reason)
        assertTrue(fixture.files.exists("${fixture.repository}/.shogunai.json"))
    }

    @Test
    fun `nothing is replaced at startup on a clean machine`() = runTest {
        assertEquals(emptyList(), migrate.replaceUserIntegrations())
    }

    @Test
    fun `repository hooks already up to date when the migration reaches them are not listed to commit`() = runTest {
        val detected = InMemoryFileManager()
        detected.createDirectory("${fixture.repository}/.git")
        detected.writeText(fixture.projectSettings, LEGACY_STOP_HOOK)
        val detect = DetectLegacyLeftoversUseCase(fixture.locations, detected, ClaudeCodeHooks(detected), { null }, { false }, { InstallChannel.HOMEBREW })
        fixture.hooks.install(ClaudeCodeHooks.projectSettings(fixture.repository)).getOrThrow()
        val settings = fixture.files.readText(fixture.projectSettings)

        val report = MigrateLegacyLeftoversUseCase(detect, fixture.files, fixture.hooks, kmp, steps)(fixture.workingDirectory)

        assertEquals(listOf(LegacyLeftover.Hooks(ClaudeCodeHooks.projectSettings(fixture.repository))), report.cleaned)
        assertEquals(emptyList(), report.changedFiles)
        assertEquals(settings, fixture.files.readText(fixture.projectSettings))
    }

    @Test
    fun `settings rewritten as user hooks are still listed when the home folder is a repository`() = runTest {
        fixture.create("/home/dev/.git")
        fixture.legacyHooks(fixture.userSettings)

        val report = migrate("/home/dev")

        assertEquals(HooksInstallState.INSTALLED, fixture.hooks.status(fixture.userSettings).getOrThrow().state)
        assertEquals(listOf(fixture.userSettings), report.changedFiles)
    }

    private companion object {
        const val LEGACY_STOP_HOOK = """{"hooks":{"Stop":[{"hooks":[{"type":"command","command":"shogun hook stop"}]}]}}"""
    }
}
