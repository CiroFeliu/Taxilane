package dev.taxilane.smoke

import dev.taxilane.ui.projectconfig.RepositoryConfigField
import dev.taxilane.ui.projectconfig.SaveOutcome
import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.LauncherFiles
import java.io.IOException
import dev.taxilane.domain.FakeFileManager
import dev.taxilane.domain.FakeProjectRepository
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.io.UserPathEntries
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RepositoryProvisioning
import dev.taxilane.domain.model.UserFile
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.usecase.ClaudeCodeHooks
import dev.taxilane.domain.usecase.CommandLineTool
import dev.taxilane.domain.model.CommandLineToolState
import dev.taxilane.domain.model.HooksInstallState
import dev.taxilane.ui.projectconfig.ProjectConfigViewModel
import dev.taxilane.ui.projectconfig.RepositoryInspection
import dev.taxilane.ui.shell.ClaudeHooksState
import dev.taxilane.ui.shell.FakeLauncherFiles
import dev.taxilane.ui.shell.NoticeDismissal
import dev.taxilane.ui.shell.TourActions
import dev.taxilane.ui.shell.TourState
import dev.taxilane.ui.shell.TourStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SmokeTestScenarioTest {

    private val launcherFiles = FakeLauncherFiles()
    private val settingsFiles = FakeFileManager()
    private var hooksFiles: FileManager = settingsFiles
    private val userPath = mutableListOf<String>()
    private val projects = FakeProjectRepository()
    private val root = Files.createTempDirectory("smoke-test").toFile()
    private val repository = File(root, "main-repo").apply { mkdirs() }
    private var tourCreated = 0
    private var tourEnded = 0
    private var tourProject: Project? = null
    private var settingsPath: () -> String = { SETTINGS }
    private var tourCreation: Result<Unit> = Result.success(Unit)
    private var tourEnd: Result<Unit> = Result.success(Unit)
    private var prepareForm: (ProjectConfigViewModel) -> Unit = {}

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        File(repository, ".env.local").writeText("GREETING=hello\n")
        File(repository, "config").mkdirs()
        File(repository, "config/local.json").writeText("{\"port\": 8080}\n")
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        root.deleteRecursively()
    }

    private fun macTool() = CommandLineTool(
        os = HostOs.MACOS,
        appLauncher = "/Applications/Taxilane.app/Contents/MacOS/Taxilane",
        home = "/Users/dev",
        pathFolders = { listOf("/usr/bin", "/bin", "/opt/homebrew/bin") },
        userBinFolders = listOf("/opt/homebrew/bin", "/usr/local/bin", "/Users/dev/.local/bin"),
        findTaxilane = { launcherFiles.links.keys.firstOrNull() },
        files = launcherFiles,
        userPath = recordingUserPath(),
    ).also {
        launcherFiles.writable += "/opt/homebrew/bin"
        launcherFiles.others += "/Applications/Taxilane.app/Contents/MacOS/Taxilane"
    }

    private fun linuxToolWithoutLocalBinOnPath() = CommandLineTool(
        os = HostOs.LINUX,
        appLauncher = "/opt/taxilane/bin/Taxilane",
        home = "/home/dev",
        pathFolders = { listOf("/usr/bin", "/bin") },
        userBinFolders = listOf("/home/dev/.local/bin"),
        findTaxilane = { null },
        files = launcherFiles,
        userPath = recordingUserPath(),
    ).also { launcherFiles.others += "/opt/taxilane/bin/Taxilane" }

    private fun windowsTool() = CommandLineTool(
        os = HostOs.WINDOWS,
        appLauncher = "C:\\Program Files\\Taxilane\\Taxilane.exe",
        home = "C:\\Users\\dev",
        pathFolders = { listOf("C:\\Windows\\system32") },
        userBinFolders = emptyList(),
        findTaxilane = { null },
        files = launcherFiles,
        userPath = recordingUserPath(),
    ).also { launcherFiles.others += "C:\\Program Files\\Taxilane\\runtime\\bin\\java.exe" }

    private fun recordingUserPath() = object : UserPathEntries {
        override suspend fun contains(folder: String) = folder in userPath
        override suspend fun add(folder: String) {
            userPath += folder
        }
        override suspend fun remove(folder: String) {
            userPath -= folder
        }
    }

    private fun scenario(
        tool: CommandLineTool = macTool(),
        declared: List<String> = listOf("config/local.json"),
        createWorktree: suspend (ProjectConfig, String) -> Result<Worktree> = ::copyingWorktree,
        inspect: suspend (String) -> Result<RepositoryInspection> = { Result.success(RepositoryInspection(it, "main")) },
    ): SmokeTestScenario {
        val hooks = ClaudeHooksState(
            hooks = ClaudeCodeHooks(hooksFiles),
            settingsPath = { settingsPath() },
            tool = tool,
            installNotice = NoticeDismissal({ false }) {},
            repairNotice = NoticeDismissal({ false }) {},
        )
        val tour = TourState(
            TourActions(
                create = {
                    tourCreated++
                    tourCreation.map { sampleProject("Taxilane tour", "/home/dev/.taxilane/tour/repository") }.onSuccess { tourProject = it }
                },
                end = {
                    tourEnded++
                    tourProject = null
                    tourEnd
                },
                existingProject = { tourProject },
                leftoverFolder = { false },
                toolAvailable = {
                    hooks.refresh()
                    hooks.toolStatus?.state == CommandLineToolState.AVAILABLE
                },
                offered = { false },
                rememberOffered = {},
            ),
        )
        val provisioning = FakeRepositoryProvisioningSource(mapOf(repository.path to RepositoryProvisioning(copyPatterns = declared)))
        return SmokeTestScenario(
            hooks = hooks,
            tour = tour,
            projectForm = { ProjectConfigViewModel(projects, provisioning, null, inspectRepository = inspect).also(prepareForm) },
            declaredCopies = { provisioning.read(it).copyPatterns },
            createWorktree = createWorktree,
        )
    }

    private fun copyingWorktree(config: ProjectConfig, taskId: String): Result<Worktree> {
        val worktree = File(root, "main-repo-worktrees/$taskId").apply { mkdirs() }
        (config.secretFiles + "config/local.json").forEach { entry ->
            File(repository, entry).copyTo(File(worktree, entry), overwrite = true)
        }
        return Result.success(Worktree(worktree.path, "feature/$taskId"))
    }

    private fun sampleProject(name: String, path: String) =
        Project("tour-id", name, ProjectConfig(baseRepositoryPath = path, worktreesRoot = "$path-worktrees", secretFiles = emptyList()))

    private fun run(scenario: SmokeTestScenario, repositoryPath: String? = repository.path, localFiles: List<String> = listOf(".env.local")) =
        runBlocking { scenario.run(repositoryPath, localFiles) }

    private fun SmokeTestReport.status(name: SmokeStepName) = steps.single { it.name == name }.status

    private fun SmokeTestReport.detail(name: SmokeStepName) = steps.single { it.name == name }.detail

    @Test
    fun `on a Mac opened from the Dock it installs the command into Homebrew's folder, the hooks, and copies the local files`() {
        val report = run(scenario())

        assertTrue(report.passed)
        assertEquals(0, report.exitStatus)
        assertEquals(CommandLineToolState.AVAILABLE, report.commandLineTool?.state)
        assertEquals("/opt/homebrew/bin", report.commandLineTool?.folder)
        assertEquals("/Applications/Taxilane.app/Contents/MacOS/Taxilane", launcherFiles.links["/opt/homebrew/bin/taxilane"])
        assertEquals(SmokeStepStatus.PASSED, report.status(SmokeStepName.INSTALL_COMMAND))
        assertEquals(HooksInstallState.INSTALLED, report.hooksState)
        assertEquals(TourStep.OPEN_AGENT, report.tourReached)
        assertFalse(report.tourToolStepShown)
        assertEquals(listOf(".env.local", "config/local.json"), report.copiedFiles)
    }

    @Test
    fun `a command already available is left as it is`() {
        launcherFiles.links["/opt/homebrew/bin/taxilane"] = "/Applications/Taxilane.app/Contents/MacOS/Taxilane"

        val report = run(scenario())

        assertEquals(SmokeStepStatus.SKIPPED, report.status(SmokeStepName.INSTALL_COMMAND))
        assertEquals(SmokeStepStatus.PASSED, report.status(SmokeStepName.INSTALL_HOOKS))
        assertTrue(report.passed)
    }

    @Test
    fun `without a writable folder on the PATH the command lands in local bin and the hooks aren't offered`() {
        val report = run(scenario(tool = linuxToolWithoutLocalBinOnPath()))

        assertEquals(CommandLineToolState.INSTALLED_NOT_ON_PATH, report.commandLineTool?.state)
        assertEquals("/home/dev/.local/bin", report.commandLineTool?.folder)
        assertEquals(SmokeStepStatus.SKIPPED, report.status(SmokeStepName.INSTALL_HOOKS))
        assertEquals(HooksInstallState.MISSING, report.hooksState)
        assertTrue(settingsFiles.writtenTexts.isEmpty())
        assertTrue(report.tourToolStepShown)
        assertEquals(TourStep.OPEN_AGENT, report.tourReached)
        assertTrue(report.passed)
    }

    @Test
    fun `on Windows it installs the command script, asks for a restart and installs the hooks`() {
        val report = run(scenario(tool = windowsTool()))

        assertEquals(CommandLineToolState.INSTALLED_NOT_ON_PATH, report.commandLineTool?.state)
        assertEquals(true, report.commandLineTool?.restartNeeded)
        assertEquals(listOf("C:\\Users\\dev\\.taxilane\\bin"), userPath)
        assertEquals(HooksInstallState.INSTALLED, report.hooksState)
        assertFalse(report.repairSuggested)
        assertTrue(report.passed)
    }

    @Test
    fun `on a Windows install updated from before the shell script it reports the suggested repair and repairs`() {
        val folder = "C:\\Users\\dev\\.taxilane\\bin"
        val tool = windowsTool()
        ClaudeCodeHooks(settingsFiles).install(UserFile("/home/dev/.claude/settings.json"))
        userPath += folder
        launcherFiles.texts["$folder\\taxilane.cmd"] = "@\"C:\\Program Files\\Taxilane\\runtime\\bin\\java.exe\" dev.taxilane.MainKt %*"

        val report = run(scenario(tool = tool))

        assertTrue(report.repairSuggested)
        assertEquals("INCOMPLETE at $folder\\taxilane.cmd", report.detail(SmokeStepName.READ_COMMAND))
        assertEquals(SmokeStepStatus.PASSED, report.status(SmokeStepName.INSTALL_COMMAND))
        assertEquals(true, report.commandLineTool?.usableByHooks)
        assertTrue("$folder\\taxilane" in launcherFiles.texts)
        assertTrue(report.passed)
    }

    @Test
    fun `the tour is ended after it reaches its agent step`() {
        run(scenario())

        assertEquals(1, tourCreated)
        assertEquals(1, tourEnded)
        assertNull(tourProject)
    }

    @Test
    fun `the project keeps the local files it was given`() {
        run(scenario())

        assertEquals(listOf(".env.local"), projects.list().single().config.secretFiles)
        assertEquals(repository.path, projects.list().single().config.baseRepositoryPath)
    }

    @Test
    fun `a local file missing from the worktree fails the check naming it`() {
        val report = run(scenario(createWorktree = { _, taskId ->
            val worktree = File(root, "main-repo-worktrees/$taskId").apply { mkdirs() }
            Result.success(Worktree(worktree.path, "feature/$taskId"))
        }))

        assertEquals(SmokeStepStatus.FAILED, report.status(SmokeStepName.CHECK_FILES))
        assertTrue(".env.local wasn't copied" in report.detail(SmokeStepName.CHECK_FILES))
        assertFalse(report.passed)
        assertEquals(1, report.exitStatus)
    }

    @Test
    fun `a copied file that differs from the base fails the check`() {
        val report = run(scenario(createWorktree = { config, taskId ->
            copyingWorktree(config, taskId).onSuccess { File(it.path, "config/local.json").writeText("{}") }
        }))

        assertTrue("config/local.json differs" in report.detail(SmokeStepName.CHECK_FILES))
        assertFalse(report.passed)
    }

    @Test
    fun `a worktree that can't be created fails with its error and skips the check`() {
        val report = run(scenario(createWorktree = { _, _ -> Result.failure(WorktreeError.LocalFileUnreadable("${repository.path}/.env.local", "permission denied")) }))

        assertEquals(SmokeStepStatus.FAILED, report.status(SmokeStepName.CREATE_WORKTREE))
        assertEquals(SmokeStepStatus.SKIPPED, report.status(SmokeStepName.CHECK_FILES))
        assertFalse(report.passed)
    }

    @Test
    fun `without a repository the project step fails and the later steps are skipped`() {
        val report = run(scenario(), repositoryPath = null)

        assertTrue(SmokeTestScenario.REPOSITORY_VARIABLE in report.detail(SmokeStepName.ADD_PROJECT))
        assertEquals(SmokeStepStatus.SKIPPED, report.status(SmokeStepName.CREATE_WORKTREE))
        assertEquals(SmokeStepStatus.SKIPPED, report.status(SmokeStepName.CHECK_FILES))
        assertEquals(1, report.exitStatus)
    }

    @Test
    fun `a folder that isn't a repository fails the project step naming it`() {
        val report = run(scenario(inspect = { Result.failure(WorktreeError.RepositoryNotFound(it)) }), repositoryPath = "/tmp/not-a-repo")

        assertEquals(SmokeStepStatus.FAILED, report.status(SmokeStepName.ADD_PROJECT))
        assertTrue("/tmp/not-a-repo" in report.detail(SmokeStepName.ADD_PROJECT))
        assertTrue(projects.list().isEmpty())
    }

    private fun toolThatCannotBeFound() = CommandLineTool(
        os = HostOs.MACOS,
        appLauncher = "/Applications/Taxilane.app/Contents/MacOS/Taxilane",
        home = "/Users/dev",
        pathFolders = { listOf("/usr/bin") },
        userBinFolders = listOf("/opt/homebrew/bin"),
        findTaxilane = { error("no permission") },
        files = launcherFiles,
        userPath = recordingUserPath(),
    )

    private fun toolThatCannotBeInstalled() = CommandLineTool(
        os = HostOs.MACOS,
        appLauncher = "/Applications/Taxilane.app/Contents/MacOS/Taxilane",
        home = "/Users/dev",
        pathFolders = { listOf("/usr/bin", "/opt/homebrew/bin") },
        userBinFolders = listOf("/opt/homebrew/bin"),
        findTaxilane = { null },
        files = UnwritableLauncherFiles(launcherFiles),
        userPath = recordingUserPath(),
    )

    private fun toolUnreadableOnceInstalled() = CommandLineTool(
        os = HostOs.WINDOWS,
        appLauncher = "C:\\Program Files\\Taxilane\\Taxilane.exe",
        home = "C:\\Users\\dev",
        pathFolders = { listOf("C:\\Windows\\system32") },
        userBinFolders = emptyList(),
        findTaxilane = { null },
        files = launcherFiles,
        userPath = object : UserPathEntries by recordingUserPath() {
            override suspend fun contains(folder: String) = if (folder in userPath) error("no registry") else false
        },
    ).also { launcherFiles.others += "C:\\Program Files\\Taxilane\\runtime\\bin\\java.exe" }

    private class UnwritableLauncherFiles(private val files: LauncherFiles) : LauncherFiles by files {
        override fun createLink(target: String, link: String) = throw IOException("read-only folder")
    }

    @Test
    fun `a command whose state can't be read fails and isn't installed`() {
        val report = run(scenario(tool = toolThatCannotBeFound()))

        assertEquals(SmokeStepStatus.FAILED, report.status(SmokeStepName.READ_COMMAND))
        assertEquals("state unknown", report.detail(SmokeStepName.INSTALL_COMMAND))
        assertNull(report.commandLineTool)
    }

    @Test
    fun `a command that can't be installed or read again fails with its error`() {
        val unwritable = run(scenario(tool = toolThatCannotBeInstalled()))
        val unread = run(scenario(tool = toolUnreadableOnceInstalled()))

        assertEquals(SmokeStepStatus.FAILED, unwritable.status(SmokeStepName.INSTALL_COMMAND))
        assertEquals(SmokeStepStatus.FAILED, unread.status(SmokeStepName.INSTALL_COMMAND))
    }

    @Test
    fun `hooks that can't be read, previewed or written fail the step`() {
        launcherFiles.links["/opt/homebrew/bin/taxilane"] = "/Applications/Taxilane.app/Contents/MacOS/Taxilane"
        settingsFiles.writeText("/malformed.json", "{ not json")
        var reads = 0
        settingsPath = { "/malformed.json" }
        val malformed = run(scenario())
        settingsPath = { if (reads++ == 0) SETTINGS else "/malformed.json" }
        val changed = run(scenario())
        settingsPath = { SETTINGS }
        settingsFiles.failWrites = true
        val readOnly = run(scenario())
        hooksFiles = object : FileManager by settingsFiles {
            override fun canWriteThroughLink(path: String): Boolean = true
        }
        val unwritable = run(scenario())

        assertNull(malformed.hooksState)
        assertTrue("couldn't be read" in malformed.detail(SmokeStepName.INSTALL_HOOKS))
        assertTrue("no change was offered" in changed.detail(SmokeStepName.INSTALL_HOOKS))
        assertTrue("no change was offered" in readOnly.detail(SmokeStepName.INSTALL_HOOKS))
        assertTrue("read as MISSING" in unwritable.detail(SmokeStepName.INSTALL_HOOKS))
    }

    @Test
    fun `hooks already installed are left as they are`() {
        launcherFiles.links["/opt/homebrew/bin/taxilane"] = "/Applications/Taxilane.app/Contents/MacOS/Taxilane"
        ClaudeCodeHooks(settingsFiles).install(UserFile(SETTINGS))

        assertEquals("already installed in $SETTINGS", run(scenario()).detail(SmokeStepName.INSTALL_HOOKS))
    }

    @Test
    fun `a tour left by an earlier run is started again`() {
        tourProject = sampleProject("Taxilane tour", "/home/dev/.taxilane/tour/repository")

        val report = run(scenario())

        assertEquals(SmokeStepStatus.PASSED, report.status(SmokeStepName.TOUR))
        assertEquals(2, tourEnded)
    }

    @Test
    fun `a tour that can't be created or ended fails with its error`() {
        tourCreation = Result.failure(IOException("disk full"))
        val uncreated = run(scenario())
        tourCreation = Result.success(Unit)
        tourEnd = Result.failure(object : IOException() {})
        val unended = run(scenario())

        assertTrue("stopped at CREATING: disk full" in uncreated.detail(SmokeStepName.TOUR))
        assertTrue("couldn't be ended" in unended.detail(SmokeStepName.TOUR))
    }

    @Test
    fun `a project that can't be saved fails and creates no worktree`() {
        prepareForm = { form -> form.updateAgent(0) { it.copy(command = "") } }

        val report = run(scenario())

        assertEquals("the project for ${repository.path} couldn't be saved: invalid AGENT_COMMAND", report.detail(SmokeStepName.ADD_PROJECT))
        assertEquals("no project", report.detail(SmokeStepName.CREATE_WORKTREE))
    }

    @Test
    fun `every way of not saving a project is described`() {
        assertEquals("disk full", describeOutcome(SaveOutcome.Failed(IOException("disk full"))))
        assertEquals("IOException", describeOutcome(SaveOutcome.Failed(IOException())))
        assertEquals("the repository change wasn't confirmed", describeOutcome(SaveOutcome.NeedsPreview("{}")))
        assertEquals("saved", describeOutcome(SaveOutcome.Saved(sampleProject("sample", "/sample"))))
        assertEquals("invalid repository setting GradleDaemonMaxHeap", describeOutcome(SaveOutcome.InvalidRepositoryConfig(RepositoryConfigField.GradleDaemonMaxHeap)))
    }

    @Test
    fun `without a declared local file there is nothing to check`() {
        assertEquals("no local file was declared to check", run(scenario(declared = emptyList()), localFiles = emptyList()).detail(SmokeStepName.CHECK_FILES))
    }

    @Test
    fun `a declared file gone from the base repository fails the check`() {
        val report = run(scenario(declared = listOf("gone.json")), localFiles = emptyList())

        assertTrue("gone.json is missing from the base" in report.detail(SmokeStepName.CHECK_FILES))
    }

    @Test
    fun `a declared folder only has to be there`() {
        assertEquals(listOf("config"), run(scenario(declared = listOf("config")), localFiles = emptyList()).copiedFiles)
    }

    private companion object {
        const val SETTINGS = "/home/dev/.claude/settings.json"
    }
}
