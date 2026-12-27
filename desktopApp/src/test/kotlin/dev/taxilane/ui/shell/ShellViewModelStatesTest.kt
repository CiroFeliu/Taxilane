package dev.taxilane.ui.shell

import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.CoroutineStart
import dev.taxilane.domain.FakeProjectRepository
import dev.taxilane.domain.FakeShellPreferenceRepository
import dev.taxilane.domain.io.ProjectRepository
import dev.taxilane.domain.model.FetchChoiceNotSaved
import dev.taxilane.domain.model.KnownMultirepos
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.MultirepoDeclaration
import dev.taxilane.domain.model.MultirepoUnavailability
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.ProjectsFileReplaced
import dev.taxilane.domain.model.SidebarOrder
import dev.taxilane.domain.model.UnavailableMultirepo
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.ui.machine.MachineResource
import dev.taxilane.ui.multirepo.MultirepoCatalog
import java.nio.file.AccessDeniedException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShellViewModelStatesTest {

    private fun project(id: String, base: String = "~/projects/$id", root: String = "~/projects") =
        Project(id = id, name = id, config = ProjectConfig(baseRepositoryPath = base, worktreesRoot = root, secretFiles = emptyList()))

    private val api = project("api")
    private val mobile = project("mobile")
    private val folder = "/home/dev/projects/product"
    private val lostFolder = "/home/dev/projects/lost"
    private var known = emptyList<Multirepo>()
    private var unavailable = emptyList<UnavailableMultirepo>()
    private val forgotten = mutableListOf<String>()
    private val repository = FakeProjectRepository(initialProjects = listOf(api, mobile))
    private val preferences = FakeShellPreferenceRepository()

    private fun viewModel(projects: ProjectRepository = repository, settingsProblem: WorktreeError.LocalFileUnreadable? = null) = ShellViewModel(
        projects,
        preferences,
        readSettingsProblem = { settingsProblem },
        multirepoCatalog = MultirepoCatalog { KnownMultirepos(known, unavailable) },
        forgetMultirepo = { forgotten += it },
    )

    private fun productMultirepo() =
        Multirepo(folder, MultirepoDeclaration(repos = mapOf("api" to "api"), worktreesRoot = "../product-worktrees"), approved = true)

    @Test
    fun `a refresh keeps the place a form returns to while it still exists`() {
        val viewModel = viewModel()
        viewModel.selectProject(api)
        viewModel.editProject(mobile)

        viewModel.refresh()
        viewModel.cancelForm()

        assertEquals(ShellDestination.All(projectFilter = "api"), viewModel.destination)
    }

    @Test
    fun `a form whose origin is removed returns to the fallback`() {
        val viewModel = viewModel()
        viewModel.selectProject(api)
        viewModel.editProject(mobile)

        repository.delete("api")
        viewModel.refresh()
        viewModel.cancelForm()

        assertEquals(ShellDestination.Active, viewModel.destination)
    }

    @Test
    fun `a form opened without a previous place returns to the fallback`() {
        preferences.lastDestination = null
        val viewModel = ShellViewModel(FakeProjectRepository(), preferences)

        viewModel.addProject()
        viewModel.cancelForm()

        assertNull(viewModel.destination)
    }

    @Test
    fun `a form whose origin disappeared while it was open returns to the fallback`() {
        known = listOf(productMultirepo())
        val viewModel = viewModel()
        viewModel.selectMultirepo(folder)
        viewModel.editProject(api)

        known = emptyList()
        viewModel.onProjectSaved(api, previous = api)
        viewModel.cancelForm()

        assertEquals(ShellDestination.Active, viewModel.destination)
    }

    @Test
    fun `a new project opens its worktrees with nothing to repair`() {
        val viewModel = viewModel()

        viewModel.onProjectSaved(api, previous = null)

        assertEquals(ShellDestination.All(projectFilter = "api"), viewModel.destination)
    }

    @Test
    fun `saving is only requested while the form can be saved`() {
        val viewModel = viewModel()

        viewModel.requestSaveSettings()
        assertEquals(0, viewModel.saveSettingsRequests)
        viewModel.updateCanSaveSettings(true)
        viewModel.requestSaveSettings()

        assertEquals(1, viewModel.saveSettingsRequests)
    }

    @Test
    fun `confirming a leave nobody asked for does nothing`() {
        val viewModel = viewModel()
        viewModel.selectAll()

        viewModel.confirmLeave()

        assertEquals(ShellDestination.All(), viewModel.destination)
    }

    @Test
    fun `selecting a machine resource opens it and is restored`() {
        viewModel().selectMachine(MachineResource.GRADLE_DAEMONS)

        assertEquals("machine:GRADLE_DAEMONS", preferences.lastDestination)
        assertEquals(ShellDestination.Machine(MachineResource.GRADLE_DAEMONS), viewModel().destination)
    }

    @Test
    fun `a machine resource isn't restored without projects`() {
        preferences.lastDestination = "machine:GRADLE_DAEMONS"

        assertNull(viewModel(FakeProjectRepository()).destination)
    }

    @Test
    fun `an unknown folder has no sidebar entries`() {
        assertEquals(emptyList(), viewModel().sidebarKeys(SidebarLevel.Folder("/home/dev/projects/unknown")))
    }

    @Test
    fun `moving an entry to its own place saves the level once and then nothing more`() {
        val viewModel = viewModel()
        val keys = viewModel.sidebarKeys(SidebarLevel.TopLevel)

        viewModel.moveSidebarEntry(SidebarLevel.TopLevel, keys.first(), 0)
        assertEquals(keys, preferences.sidebarOrder.topLevel)
        preferences.sidebarOrder = SidebarOrder()
        viewModel.moveSidebarEntry(SidebarLevel.TopLevel, keys.first(), 0)

        assertEquals(SidebarOrder(), preferences.sidebarOrder)
    }

    @Test
    fun `adding a multirepo asks for it, can be dismissed and opens the one added`() {
        val viewModel = viewModel()

        viewModel.addMultirepo(folder)
        assertEquals(AddMultirepoRequest(folder), viewModel.addMultirepoRequest)
        viewModel.dismissAddMultirepo()
        assertNull(viewModel.addMultirepoRequest)
        viewModel.addMultirepo()
        known = listOf(productMultirepo())
        viewModel.onMultirepoAdded(folder)

        assertNull(viewModel.addMultirepoRequest)
        assertEquals(ShellDestination.MultirepoView(folder), viewModel.destination)
        assertEquals(listOf(folder), viewModel.memberships.map { it.folder })
    }

    @Test
    fun `a changed multirepo is read again`() {
        val viewModel = viewModel()
        known = listOf(productMultirepo())

        viewModel.onMultirepoChanged()

        assertEquals(listOf(folder), viewModel.memberships.map { it.folder })
    }

    @Test
    fun `confirming a removal nobody asked for forgets nothing`() {
        viewModel().confirmMultirepoRemoval()

        assertTrue(forgotten.isEmpty())
    }

    @Test
    fun `removing a collapsed unavailable multirepo also forgets that it was collapsed`() {
        unavailable = listOf(UnavailableMultirepo(lostFolder, MultirepoUnavailability.FolderUnreachable))
        val viewModel = viewModel()
        viewModel.toggleMultirepoCollapsed(lostFolder)

        viewModel.requestMultirepoRemoval(lostFolder)
        unavailable = emptyList()
        viewModel.confirmMultirepoRemoval()

        assertEquals(listOf(lostFolder), forgotten)
        assertTrue(lostFolder !in preferences.collapsedMultirepos)
    }

    @Test
    fun `deleting a collapsed multirepo forgets that it was collapsed and returns to the fallback`() {
        known = listOf(productMultirepo())
        val viewModel = viewModel()
        viewModel.toggleMultirepoCollapsed(folder)
        viewModel.editMultirepo(folder)

        known = emptyList()
        viewModel.onMultirepoDeleted(folder)

        assertTrue(folder !in preferences.collapsedMultirepos)
        assertEquals(ShellDestination.Active, viewModel.destination)
    }

    @Test
    fun `a project saved without moving opens its worktrees with nothing to repair`() {
        val viewModel = viewModel()

        viewModel.onProjectSaved(api, previous = api)

        assertEquals(ShellDestination.All(projectFilter = "api"), viewModel.destination)
    }

    @Test
    fun `a project whose repository or worktrees folder moved opens its worktrees to repair them`() {
        val viewModel = viewModel()

        viewModel.onProjectSaved(project("api", base = "~/elsewhere/api"), previous = api)
        assertEquals(ShellDestination.All("api", previousWorktreesRoot = "~/projects"), viewModel.destination)
        viewModel.onProjectSaved(project("api", root = "~/elsewhere"), previous = api)
        assertEquals(ShellDestination.All("api", previousWorktreesRoot = "~/projects"), viewModel.destination)
    }

    @Test
    fun `remembering the fetch for an unknown project saves nothing`() {
        viewModel().rememberFetchBeforeCreate("unknown", fetch = true)

        assertEquals(listOf(api, mobile), repository.list())
    }

    @Test
    fun `a fetch option that can't be saved is reported and the project keeps its value`() {
        val failure = AccessDeniedException("~/.taxilane/projects.json")
        val readOnly = object : ProjectRepository by repository {
            override fun save(project: Project) = throw failure
        }
        val viewModel = viewModel(readOnly)

        viewModel.rememberFetchBeforeCreate("mobile", fetch = true)
        viewModel.rememberFetchBeforeCreate("mobile", fetch = true)

        val reported = assertIs<FetchChoiceNotSaved>(viewModel.fileProblems.single())
        assertEquals("mobile", reported.projectName)
        assertEquals(failure, reported.cause)
        assertFalse(viewModel.projects.single { it.id == "mobile" }.config.fetchBeforeCreate)
    }

    @Test
    fun `a projects file replaced by a save is shown once and the recent projects are kept`() {
        val replaced = ProjectsFileReplaced("~/.taxilane/projects.json", "unexpected token")
        preferences.saveRecentProjects(listOf("api", "mobile"))
        var pending: ProjectsFileReplaced? = null
        val acknowledged = mutableListOf<List<Throwable>>()
        val viewModel = ShellViewModel(
            repository,
            preferences,
            readProjectsReplaced = { pending },
            acknowledgeFileProblems = { acknowledged += it },
        )

        repository.delete("api")
        pending = replaced
        viewModel.rememberFetchBeforeCreate("mobile", fetch = true)
        viewModel.refresh()

        assertEquals(listOf<Throwable>(replaced), viewModel.fileProblems)
        assertEquals(listOf("api", "mobile"), viewModel.recentProjects)

        viewModel.dismissFileProblems()

        assertEquals(listOf(listOf<Throwable>(replaced)), acknowledged)
        assertEquals(emptyList(), viewModel.fileProblems)
    }

    @Test
    fun `the project of a destination is the one it references`() {
        val viewModel = viewModel()

        assertEquals(api, viewModel.projectFor(ShellDestination.ProjectSettings("api")))
        assertNull(viewModel.projectFor(ShellDestination.ProjectSettings("unknown")))
        assertNull(viewModel.projectFor(ShellDestination.Active))
    }

    @Test
    fun `removing the last project leaves no destination`() {
        val repository = FakeProjectRepository(initialProjects = listOf(api))
        val viewModel = viewModel(repository)

        viewModel.removeProject(api)

        assertNull(viewModel.destination)
        assertNull(preferences.lastDestination)
    }

    @Test
    fun `a settings problem already reported by the projects file isn't reported twice`() {
        val problem = WorktreeError.LocalFileUnreadable("~/.taxilane/projects.json", "unexpected token")
        val unreadable = object : ProjectRepository by repository {
            override fun list(): List<Project> = throw problem
        }

        val viewModel = viewModel(unreadable, settingsProblem = problem)

        assertEquals(listOf(problem), viewModel.fileProblems)
    }

    @Test
    fun `an unreadable settings file is reported once, next to an unreadable projects file`() {
        val settings = WorktreeError.LocalFileUnreadable("/home/dev/.taxilane/settings.json", "malformed")
        val projects = WorktreeError.LocalFileUnreadable("/home/dev/.taxilane/projects.json", "malformed")
        fun problemsWhenListingFailsWith(error: WorktreeError.LocalFileUnreadable) = ShellViewModel(
            object : ProjectRepository by FakeProjectRepository() {
                override fun list(): List<Project> = throw error
            },
            FakeShellPreferenceRepository(),
            { settings },
        ).fileProblems

        assertEquals(listOf<Throwable>(projects, settings), problemsWhenListingFailsWith(projects))
        assertEquals(listOf<Throwable>(settings), problemsWhenListingFailsWith(settings))
    }

    @Test
    fun `a background refresh overtaken by another one changes nothing`() = runTest {
        val background = StandardTestDispatcher(testScheduler)
        val viewModel = ShellViewModel(FakeProjectRepository(), FakeShellPreferenceRepository(), multirepoCatalog = MultirepoCatalog(background) { KnownMultirepos(emptyList(), emptyList()) })
        val stale = async(start = CoroutineStart.UNDISPATCHED) { viewModel.refreshInBackground() }

        viewModel.refresh()

        assertNull(stale.await())
    }

    @Test
    fun `an unreadable settings file is reported next to a replaced projects file`() {
        val replaced = ProjectsFileReplaced("/home/dev/.taxilane/projects.json", "malformed")
        val settings = WorktreeError.LocalFileUnreadable("/home/dev/.taxilane/settings.json", "malformed")

        val viewModel = ShellViewModel(repository, preferences, { settings }, readProjectsReplaced = { replaced })

        assertEquals(listOf<Throwable>(replaced, settings), viewModel.fileProblems)
    }
}
