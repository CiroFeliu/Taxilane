package dev.taxilane

import dev.taxilane.domain.FakeMultirepoSource
import dev.taxilane.domain.FakeRepositoryTrust
import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.BranchType
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.MultirepoDeclaration
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.usecase.GroupRepositoryResult
import dev.taxilane.domain.usecase.MultirepoMember
import dev.taxilane.engine.fakeEnginePorts
import dev.taxilane.infrastructure.NioFileManager
import dev.taxilane.ui.multirepo.FolderInspection
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MultirepoWiringTest {

    private val world = WiringWorld()
    private val folder = world.home.resolve("product").apply { mkdirs() }.invariantSeparatorsPath
    private val app = repository("$folder/product-app")
    private val api = repository("$folder/Product-api")
    private val source = FakeMultirepoSource()
    private val container = world.container(
        fakeEnginePorts(
            executor = world.executor,
            fileManager = NioFileManager(),
            trust = FakeRepositoryTrust(approvesEverything = true),
            multirepos = source,
        ),
    )
    private val setup = container.multirepoSetup

    private fun repository(path: String): String {
        File(path, ".git").mkdirs()
        world.git.repository(path)
        return path
    }

    private suspend fun inspect(path: String): FolderInspection =
        setup.inspect(path).let { inspection -> inspection.copy(repositories = inspection.repositories.map { File(it).invariantSeparatorsPath }) }

    private suspend fun multirepo(): Multirepo {
        val created = setup.init(folder).getOrThrow()
        val withApp = setup.addRepository(created, "app", app, useProposedFolder = true).getOrThrow()
        assertEquals("app", withApp.alias)
        setup.addRepository(current(), "api", api, useProposedFolder = false).getOrThrow()
        return current()
    }

    private fun current(): Multirepo = assertNotNull(setup.read(folder))

    @AfterTest
    fun cleanUp() = world.close()

    @Test
    fun `a folder is inspected for the repositories right under it`() = runTest {
        File(folder, "notes").mkdirs()
        File(folder, ".hidden").mkdirs()
        File(folder, "README.md").writeText("product")

        assertEquals(FolderInspection(null, listOf(api, app)), inspect(folder))
        assertEquals(FolderInspection(null, emptyList()), inspect(app))
        assertEquals(FolderInspection(app, emptyList()), inspect("$app/src"))
        assertEquals(FolderInspection(null, emptyList()), inspect("$folder/gone"))
    }

    @Test
    fun `a repository is told from a folder inside one and from an ordinary folder`() = runTest {
        assertTrue(setup.isRepository(app))
        assertFalse(setup.isRepository("$app/src"))
        assertFalse(setup.isRepository(folder))
        assertTrue(setup.belongsToRepository("$app/src"))
        assertFalse(setup.belongsToRepository(folder))
    }

    @Test
    fun `a multirepo is created with its repositories and their projects`() = runTest {
        val multirepo = multirepo()

        assertEquals(listOf("app", "api"), multirepo.aliases)
        assertEquals(setOf(app, api), setup.projects().map { it.config.baseRepositoryPath }.toSet())
        assertNull(setup.read("$folder/gone"))
        source.unreadable[folder] = IllegalStateException("malformed")
        assertNull(setup.read(folder))
    }

    @Test
    fun `each setting of a multirepo is written to its declaration`() = runTest {
        multirepo()

        setup.setName(current(), "Product").getOrThrow()
        setup.renameRepository(current(), "api", "backend").getOrThrow()
        setup.setDefaults(current(), listOf("app")).getOrThrow()
        setup.setSharedVariables(current(), mapOf("app" to mapOf("API_URL" to "http://localhost"))).getOrThrow()
        setup.setWorktreesRoot(current(), "$folder/worktrees").getOrThrow()
        setup.setAgent(current(), AgentLaunchConfig(agentCommand = "codex")).getOrThrow()

        val declaration = current().declaration
        assertEquals("Product", declaration.name)
        assertEquals(listOf("app", "backend"), declaration.repos.keys.toList())
        assertEquals(listOf("app"), declaration.defaultRepos)
        assertEquals("http://localhost", declaration.env?.byAlias?.get("app")?.get("API_URL"))
        assertEquals("worktrees", declaration.worktreesRoot)
        assertEquals("codex", current().localAgent?.agentCommand)

        setup.removeRepository(current(), "backend").getOrThrow()
        assertEquals(listOf("app"), current().aliases)
        setup.delete(current()).getOrThrow()
        assertNull(setup.read(folder))
    }

    @Test
    fun `the folder's own repository is the workspace until it is cleared`() = runTest {
        multirepo()
        repository(folder)

        setup.setWorkspace(current(), "docs", default = true).getOrThrow()
        assertEquals("docs", current().workspaceRepository?.alias)
        setup.clearWorkspace(current()).getOrThrow()
        assertNull(current().workspaceRepository)
        setup.detectWorkspace(current()).getOrThrow()
        assertNotNull(current().workspaceRepository)
    }

    @Test
    fun `the workspace's repository becomes a project once and names its multirepo`() = runTest {
        multirepo()
        assertFalse(container.registerWorkspaceProject(current()))
        repository(folder)

        assertTrue(container.registerWorkspaceProject(current()))
        assertFalse(container.registerWorkspaceProject(current()))
        assertEquals(current().name, container.multirepoNameOfWorkspace(folder))
        assertNull(container.multirepoNameOfWorkspace(app))
        val gone = Multirepo("$folder-gone", MultirepoDeclaration(), folderIsRepository = true)
        assertFalse(container.registerWorkspaceProject(gone))
    }

    @Test
    fun `a declared multirepo is trusted and registered with its projects`() = runTest {
        source.approveAll = false
        source.write(folder, MultirepoDeclaration(repos = mapOf("app" to "product-app"), worktreesRoot = "../worktrees"))

        val registered = setup.register(current()).getOrThrow()

        assertTrue(registered.trustedNow)
        assertEquals(listOf(app), registered.registeredProjects.map { it.config.baseRepositoryPath })
        assertTrue(setup.trust(current()).getOrThrow().approved)
        assertTrue(container.multirepoActions.trust(current()).isSuccess)
        assertEquals(listOf(folder), container.knownMultirepos().available.map { it.folder })
        container.forgetMultirepo(folder)
        assertEquals(emptyList(), source.known)
    }

    @Test
    fun `a change is created in every repository and found as a group`() = runTest {
        multirepo()
        val members = setup.projects().map { MultirepoMember(it.name, it.config) }
        val seen = mutableListOf<GroupRepositoryResult>()

        val creation = container.multirepoActions.createGroup(members, "TASK-9", BranchType.FEATURE, false) { seen += it }.getOrThrow()

        assertEquals("feature/TASK-9", creation.branch)
        assertEquals(members.map { it.alias }, seen.map { it.alias })
        assertEquals(listOf("feature/TASK-9"), setup.detectGroups(members).map { it.branch })
        val group = setup.detectGroups(members).single()
        assertEquals(setOf(RunnerId.HERDR, RunnerId.ORCA), container.multirepoActions.installedRunners)
        assertTrue(container.multirepoActions.openGroup(RunnerId.ORCA, group).isSuccess)
        assertTrue(container.multirepoActions.openAgent(RunnerId.HERDR, current()).isSuccess)
    }
}
