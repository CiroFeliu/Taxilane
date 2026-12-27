package dev.taxilane.ui.worktree

import dev.taxilane.domain.usecase.AgentDetection
import kotlin.test.assertFalse
import dev.taxilane.domain.usecase.WorktreeResourcePlan
import dev.taxilane.domain.usecase.StopHeadlessAppUseCase
import dev.taxilane.domain.usecase.RepairWorktreesUseCase
import dev.taxilane.domain.usecase.RemoveWorktreeUseCase
import dev.taxilane.domain.usecase.ReleasedResources
import dev.taxilane.domain.usecase.HeadlessAppWorktrees
import dev.taxilane.domain.usecase.CloseOrcaTerminalsUseCase
import dev.taxilane.domain.usecase.CloseHerdrWorkspacesUseCase
import dev.taxilane.domain.usecase.CloseHerdrAppSpacesUseCase
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.RepositoryProvisioning
import dev.taxilane.domain.model.RepositoryProviders
import dev.taxilane.domain.model.OrcaTerminal
import dev.taxilane.domain.model.HerdrAppTerminal
import dev.taxilane.domain.model.HerdrAppSpace
import dev.taxilane.domain.model.HerdrAppError
import dev.taxilane.domain.model.DesktopAppProvider
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeOrcaClient
import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakeHerdrAppClient
import dev.taxilane.domain.FakeHeadlessAppLauncher
import dev.taxilane.domain.FakeAppWindowService
import dev.taxilane.WorktreeUseCases
import dev.taxilane.ReleaseResourcesUseCases
import dev.taxilane.HerdrUseCases
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.hasText
import dev.taxilane.domain.ScriptedShellCommandExecutor
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.taxilane.GradleUseCases
import dev.taxilane.domain.FakeFileManager
import dev.taxilane.domain.FakeGradleDaemonSource
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.failure
import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.success
import dev.taxilane.domain.model.GradleProvider
import dev.taxilane.domain.model.GroupedView
import dev.taxilane.domain.model.Grouping
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.MultirepoDeclaration
import dev.taxilane.domain.usecase.ListGradleDaemonsUseCase
import dev.taxilane.domain.usecase.StopGradleDaemonsUseCase
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.machine.MachineResource
import dev.taxilane.ui.multirepo.multirepoMemberships
import dev.taxilane.ui.shell.LocalAppMessages
import dev.taxilane.ui.shell.rememberAppMessages
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.usecase.ListWorktreesUseCase
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.AgentState
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalTestApi::class)
class WorktreeListPaneUiTest {

    private val strings = EnglishStrings
    private val divergence = listOf("git", "rev-list", "--left-right", "--count", "origin/main...HEAD")
    private val unmerged: (List<String>) -> CommandResult? = { command ->
        if (command == divergence) success(command, "0\t1\n") else null
    }
    private val app = FakeWorktreeRepository(
        "app",
        listOf("/home/dev/projects/app-TASK-1" to "feature/TASK-1", "/home/dev/projects/app-loose" to "feature/loose"),
        unmerged,
    )
    private val api = FakeWorktreeRepository("api", listOf("/home/dev/projects/api-TASK-1" to "feature/TASK-1"), unmerged)
    private val product = Multirepo(
        "/home/dev/projects/product",
        MultirepoDeclaration(repos = mapOf("app" to app.base, "api" to api.base), worktreesRoot = "../product-worktrees"),
        approved = true,
    )

    private fun ComposeUiTest.show(
        board: WorktreeBoard,
        width: Dp = 1000.dp,
        onOpenMachine: (MachineResource) -> Unit = {},
        onOpenGroup: (GroupTag) -> Unit = {},
        awaitLoad: Boolean = true,
    ) {
        setContent {
            val messages = rememberAppMessages()
            CompositionLocalProvider(LocalAppMessages provides messages) {
                MaterialTheme {
                    Box(Modifier.size(width, 700.dp)) {
                        WorktreeScreen(board, onOpenProjectSettings = {}, onSeeAll = {}, onOpenMachine = onOpenMachine, onOpenGroup = onOpenGroup)
                    }
                }
            }
        }
        if (awaitLoad) waitUntil(timeoutMillis = 5_000) { board.isCatalogLoaded }
    }

    private fun ComposeUiTest.waitForText(text: String) {
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun productBoard(): WorktreeBoard {
        val board = uiBoard(listOf(app, api))
        board.syncMultirepos(multirepoMemberships(listOf(product), board.projects))
        return board
    }

    @Test
    fun `the multirepo view lists changes and loose worktrees and moves the selection with the keyboard`() = runComposeUiTest {
        val board = productBoard()
        board.showMultirepo(product.folder)
        show(board)
        waitUntil(timeoutMillis = 5_000) { board.changeView.groups.isNotEmpty() }
        waitForText("TASK-1")

        val row = onAllNodesWithText("loose", substring = true).onFirst()
        row.performClick()
        row.performKeyInput { pressKey(Key.DirectionDown) }
        row.performKeyInput { pressKey(Key.DirectionUp) }
        row.performKeyInput {
            keyDown(Key.ShiftLeft)
            pressKey(Key.Enter)
            keyUp(Key.ShiftLeft)
        }
        row.performKeyInput { pressKey(Key.Enter) }
        row.performKeyInput { pressKey(Key.A) }
        runOnIdle { assertTrue(board.selected != null) }

        runOnIdle { board.toggleChangeCollapsed("feature/TASK-1") }
        waitForIdle()
        runOnIdle { assertTrue(board.changeView.groups.single().collapsed) }
    }

    @Test
    fun `an active change expands into its worktrees and shows its multirepo from its menu`() = runComposeUiTest {
        val opened = mutableListOf<GroupTag>()
        val board = productBoard()
        board.show(null, GroupedView.ACTIVE)
        show(board, onOpenGroup = { opened += it })
        waitUntil(timeoutMillis = 5_000) { board.stateGroups.flatMap { it.items }.any { it is StateItem.Change } }

        runOnIdle { board.toggleChangeExpanded(ChangeKey(product.folder, "feature/TASK-1")) }
        waitForText("app-TASK-1")

        onAllNodesWithContentDescription(strings.moreActions).onFirst().performClick()
        waitForText("Show in multirepo")
        onNodeWithText("Show in multirepo").performClick()
        runOnIdle { assertEquals(1, opened.size) }
    }

    @Test
    fun `a project header opens the gradle daemons and its cleanup, and a row's tag opens its change`() = runComposeUiTest {
        val machines = mutableListOf<MachineResource>()
        val opened = mutableListOf<GroupTag>()
        app.respond = { null }
        api.respond = { null }
        val board = uiBoard(listOf(app, api)) { repository, useCases ->
            useCases.copy(
                gradle = GradleUseCases(
                    provider = { GradleProvider().takeIf { repository.id == "app" } },
                    listDaemons = ListGradleDaemonsUseCase(FakeGradleDaemonSource(), FakeFileManager()),
                    stopDaemons = StopGradleDaemonsUseCase(FakeGradleDaemonSource(), repository.executor),
                    isBuildCacheEnabled = { true },
                ),
            )
        }
        board.syncMultirepos(multirepoMemberships(listOf(product), board.projects))
        show(board, onOpenMachine = { machines += it }, onOpenGroup = { opened += it })
        waitForText(strings.gradleChipLabel)

        onNodeWithText(strings.gradleChipLabel).performClick()
        runOnIdle { assertEquals(listOf(MachineResource.GRADLE_DAEMONS), machines) }

        onAllNodesWithText("TASK-1 · +api").onFirst().performClick()
        runOnIdle { assertEquals(1, opened.size) }

        onAllNodesWithContentDescription(strings.moreActions).onFirst().performClick()
        waitForText(strings.cleanUp)
        onAllNodesWithText(strings.cleanUp).onLast().performClick()
        waitUntil { board.isCleanupDialogOpen }
    }

    @Test
    fun `rows show their state label only when the view isn't grouped by state`() = runComposeUiTest {
        val board = uiBoard(listOf(app, api))
        board.updateGrouping(Grouping.BY_PROJECT)
        show(board)
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithTag(STATE_LABEL_TAG, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }

        runOnIdle { board.updateGrouping(Grouping.BY_STATE) }
        waitForIdle()
        onAllNodesWithTag(STATE_LABEL_TAG, useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun `a list too narrow for the state label leaves it out while grouped by project`() = runComposeUiTest {
        val board = uiBoard(listOf(app, api))
        board.updateGrouping(Grouping.BY_PROJECT)
        show(board, width = 800.dp)
        waitForText("feature/")

        onAllNodesWithTag(STATE_LABEL_TAG, useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun `a project whose worktrees can't be listed shows its notice in every grouping`() = runComposeUiTest {
        api.respond = { command -> if (command == listOf("git", "worktree", "list", "--porcelain")) failure(command, stderr = "not a git repository") else unmerged(command) }
        val board = productBoard()
        board.updateGrouping(Grouping.BY_STATE)
        show(board)
        waitUntil(timeoutMillis = 5_000) { board.holder("api")!!.listFailure != null }
        runOnIdle { assertTrue(listItems(board).any { it is ListItem.GroupState }) }

        runOnIdle {
            board.updateGrouping(Grouping.BY_PROJECT)
            board.toggleCollapsed("api")
        }
        waitForIdle()
        runOnIdle { assertTrue(listItems(board).any { it is ListItem.GroupState }) }

        runOnIdle { board.showMultirepo(product.folder) }
        waitForIdle()
        runOnIdle { assertTrue(listItems(board).any { it is ListItem.GroupState }) }
        assertNull(board.selected)
    }

    @Test
    fun `selecting a worktree out of view scrolls it below the header in every view`() = runComposeUiTest {
        val many = FakeWorktreeRepository("many", (1..40).map { "/home/dev/projects/many-TASK-$it" to "feature/TASK-$it" })
        val board = uiBoard(listOf(many))
        show(board)
        val last = WorktreeRef("many", "/home/dev/projects/many-TASK-40")
        val middle = WorktreeRef("many", "/home/dev/projects/many-TASK-20")

        runOnIdle { board.select(last) }
        waitForText("TASK-40")
        runOnIdle { board.select(middle) }
        waitForIdle()
        runOnIdle { board.select(WorktreeRef("many", many.base)) }
        waitForIdle()

        runOnIdle { board.updateGrouping(Grouping.BY_STATE) }
        runOnIdle { board.select(last) }
        waitForIdle()
        runOnIdle { board.select(WorktreeRef("many", "/home/dev/projects/many-TASK-1")) }
        waitForIdle()
    }

    @Test
    fun `scrolling to the selection works in a project view and in a multirepo of loose worktrees`() = runComposeUiTest {
        val many = FakeWorktreeRepository("many", (1..40).map { "/home/dev/projects/many-TASK-$it" to "feature/TASK-$it" })
        val board = uiBoard(listOf(many))
        val loose = Multirepo("/home/dev/projects/loose", MultirepoDeclaration(repos = mapOf("many" to many.base), worktreesRoot = "../loose-worktrees"), approved = true)
        board.syncMultirepos(multirepoMemberships(listOf(loose), board.projects))
        board.show("many")
        show(board)

        runOnIdle { board.select(WorktreeRef("many", many.base)) }
        repeat(25) {
            runOnIdle { board.selectNext() }
            waitForIdle()
        }
        runOnIdle { board.select(WorktreeRef("many", "/home/dev/projects/many-TASK-40")) }
        waitForIdle()

        runOnIdle { board.showMultirepo(loose.folder) }
        waitForIdle()
        runOnIdle { board.select(WorktreeRef("many", "/home/dev/projects/many-TASK-40")) }
        waitForIdle()
        runOnIdle { board.select(WorktreeRef("many", "/home/dev/projects/many-TASK-1")) }
        waitForIdle()
    }

    @Test
    fun `a multirepo still listing shows its loading repository and no loose worktrees when there are none`() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>()
        app.worktrees = listOf("/home/dev/projects/app-TASK-1" to "feature/TASK-1")
        val board = uiBoard(listOf(app, api)) { repository, useCases ->
            if (repository.id != "api") {
                useCases
            } else {
                useCases.copy(
                    list = ListWorktreesUseCase(
                        repository.config,
                        object : ScriptedShellCommandExecutor() {
                            override suspend fun respond(command: List<String>, workingDirectory: String?): CommandResult {
                                gate.await()
                                return repository.executor.respond(command, workingDirectory)
                            }
                        },
                    ),
                )
            }
        }
        board.syncMultirepos(multirepoMemberships(listOf(product), board.projects))
        board.showMultirepo(product.folder)
        show(board, awaitLoad = false)
        waitUntil(timeoutMillis = 5_000) { board.holder("app")!!.hasLoaded }

        runOnIdle { assertTrue(listItems(board).any { it is ListItem.GroupState }) }
        gate.complete(Unit)
        waitUntil(timeoutMillis = 5_000) { board.changeView.groups.isNotEmpty() }
        runOnIdle { assertTrue(board.changeView.ungrouped.isEmpty()) }
    }

    @Test
    fun `a row's agent focuses it and a change's menu runs its actions`() = runComposeUiTest {
        val board = uiBoard(listOf(app, api))
        board.syncMultirepos(multirepoMemberships(listOf(product), board.projects))
        board.show(null, GroupedView.ACTIVE)
        show(board)
        waitUntil(timeoutMillis = 5_000) { board.stateGroups.isNotEmpty() }
        runOnIdle {
            board.holder("app")!!.applyAgents(
                mapOf("/home/dev/projects/app-loose" to listOf(RunningAgent("claude", AgentState.BLOCKED, herdrPaneId = "w1:p1"))),
            )
        }
        waitForIdle()
        onAllNodesWithContentDescription("Claude · needs you", substring = true, useUnmergedTree = true).onFirst().performClick()
        runOnIdle { assertEquals(WorktreeRef("app", "/home/dev/projects/app-loose"), board.selected) }

        onAllNodesWithContentDescription(strings.moreActions).onFirst().performClick()
        waitForText(strings.openAllInHerdr)
        onAllNodesWithText(strings.openAllInHerdr).onLast().performClick()
        waitForIdle()
    }

    private val loosePath = "/home/dev/projects/app-loose"

    private fun ComposeUiTest.assertNotice(
        raise: (ProjectWorktrees) -> Unit,
        dismiss: (ProjectWorktrees) -> Unit,
        customize: (FakeWorktreeRepository, WorktreeUseCases) -> WorktreeUseCases = { _, useCases -> useCases },
    ) {
        val board = uiBoard(listOf(app), customize = customize)
        board.updateGrouping(Grouping.BY_PROJECT)
        show(board)
        val holder = board.holder("app")!!
        runOnIdle { board.toggleCollapsed("app") }
        waitForIdle()
        runOnIdle { assertFalse(listItems(board).any { it is ListItem.GroupState }) }

        runOnIdle { raise(holder) }
        waitUntil(timeoutMillis = 5_000) { listItems(board).any { it is ListItem.GroupState } }
        waitForIdle()

        runOnIdle { dismiss(holder) }
        runOnIdle { assertFalse(listItems(board).any { it is ListItem.GroupState }) }
    }

    private fun ProjectWorktrees.removeLoose() = remove(worktrees.first { it.path == loosePath }, branchToDelete = null)

    @Test
    fun `a collapsed project shows an error of its own until dismissed`() = runComposeUiTest {
        assertNotice(raise = { it.repairAfterMove("/home/dev/old") }, dismiss = { it.dismissError() }) { repository, useCases ->
            useCases.copy(repair = RepairWorktreesUseCase(repository.config, repository.executor, FakeFileManager()))
        }
    }

    @Test
    fun `a collapsed project shows a Herdr workspace that couldn't be closed`() = runComposeUiTest {
        val herdr = FakeHerdrClient(openWorkspaces = mapOf(loosePath to "w2"), closeFailures = mapOf("w2" to WorktreeError.HerdrNotInstalled))
        assertNotice(raise = { it.removeLoose() }, dismiss = { it.dismissHerdrCloseFailures() }) { repository, useCases ->
            useCases.copy(remove = RemoveWorktreeUseCase(repository.config, repository.executor, CloseHerdrWorkspacesUseCase(repository.config, herdr)))
        }
    }

    @Test
    fun `a collapsed project shows Orca terminals that couldn't be closed`() = runComposeUiTest {
        val orca = FakeOrcaClient(
            terminals = mapOf(loosePath to listOf(OrcaTerminal("term_1", loosePath))),
            closeFailures = mapOf(loosePath to WorktreeError.OrcaCommandFailed(listOf("orca"), "busy")),
        )
        assertNotice(raise = { it.removeLoose() }, dismiss = { it.dismissOrcaCloseFailures() }) { repository, useCases ->
            useCases.copy(remove = RemoveWorktreeUseCase(repository.config, repository.executor, closeOrcaTerminals = CloseOrcaTerminalsUseCase(orca)))
        }
    }

    @Test
    fun `a collapsed project shows a Herdr app space that couldn't be closed`() = runComposeUiTest {
        val client = FakeHerdrAppClient(
            terminals = listOf(HerdrAppTerminal("t1", loosePath, shownAs = "TASK / 1")),
            spaces = listOf(HerdrAppSpace("sp1", "TASK", loosePath, listOf("t1"))),
            closeFailures = mapOf("sp1" to HerdrAppError.CommandFailed(listOf("herdr-app"), "no space")),
        )
        val close = CloseHerdrAppSpacesUseCase(client, {}, { _, _ -> }) { path, root -> path == root }
        assertNotice(raise = { it.removeLoose() }, dismiss = { it.herdrApp.dismissCloseFailures() }) { repository, useCases ->
            useCases.copy(remove = RemoveWorktreeUseCase(repository.config, repository.executor, closeHerdrAppSpaces = close))
        }
    }

    @Test
    fun `a collapsed project shows a headless app that couldn't be stopped`() = runComposeUiTest {
        val files = FakeFileManager()
        val pidFile = "$loosePath/desktopApp/build/run/main/main.pid"
        files.writtenProperties[pidFile] = mapOf("pid" to "4242")
        val launcher = FakeHeadlessAppLauncher(files, pidFile)
        launcher.alive += 4242L
        launcher.failStop = IllegalStateException("operation not permitted")
        val provisioning = FakeRepositoryProvisioningSource(
            mapOf(loosePath to RepositoryProvisioning(providers = RepositoryProviders(desktopApp = DesktopAppProvider(":desktopApp")))),
        )
        val stop = StopHeadlessAppUseCase(HeadlessAppWorktrees(provisioning, { "${app.base}/.git/worktrees/app-loose" }, launcher, FakeAppWindowService(), files), launcher)
        assertNotice(raise = { it.removeLoose() }, dismiss = { it.dismissHeadlessStopFailures() }) { repository, useCases ->
            useCases.copy(remove = RemoveWorktreeUseCase(repository.config, repository.executor, stopHeadlessApp = stop))
        }
    }

    @Test
    fun `a collapsed project shows resources that couldn't be released`() = runComposeUiTest {
        assertNotice(raise = { it.removeLoose() }, dismiss = { it.resourceReleases.dismiss() }) { _, useCases ->
            useCases.copy(
                releaseResources = ReleaseResourcesUseCases(
                    plan = { _, _ -> WorktreeResourcePlan(emulatorSerial = "emulator-5554") },
                    release = { ReleasedResources(failures = listOf("adb failed")) },
                ),
            )
        }
    }

    @Test
    fun `a collapsed project shows what its cleanup couldn't remove`() = runComposeUiTest {
        app.respond = { command -> if (command.take(3) == listOf("git", "worktree", "remove")) failure(command, stderr = "Permission denied") else null }
        val board = uiBoard(listOf(app))
        board.updateGrouping(Grouping.BY_PROJECT)
        show(board)
        val holder = board.holder("app")!!
        runOnIdle {
            board.toggleCollapsed("app")
            board.openCleanup()
            board.confirmCleanup()
        }
        waitUntil(timeoutMillis = 5_000) { holder.cleanupIssues != null && !board.isCleaningUp }
        runOnIdle { assertTrue(listItems(board).any { it is ListItem.GroupState }) }

        runOnIdle { holder.dismissCleanupIssues() }
        runOnIdle { assertFalse(listItems(board).any { it is ListItem.GroupState }) }
    }

    @Test
    fun `a cleanup notice says why a branch was kept and a worktree wasn't removed`() = runComposeUiTest {
        val reasons = mapOf(
            listOf("git", "merge-base") to EnglishStrings.branchKept("feature/TASK-1"),
            listOf("git", "branch") to EnglishStrings.worktreeRemovedBranchKeptFailed("feature/TASK-1", "is checked out"),
            listOf("git", "worktree", "remove") to
                EnglishStrings.cleanupFailed("/home/dev/projects/app-TASK-1", "The command did not finish within 10s: git worktree remove /home/dev/projects/app-TASK-1"),
        )
        var failing: List<String>? = null
        app.worktrees = listOf("/home/dev/projects/app-TASK-1" to "feature/TASK-1")
        app.respond = { command ->
            when {
                failing == null || command.take(failing!!.size) != failing -> null
                failing!!.size == 3 -> throw CommandExecutionException.TimedOut(command, 10.seconds)
                else -> failure(command, stderr = "is checked out")
            }
        }
        val board = uiBoard(listOf(app))
        val holder = board.holder("app")!!
        show(board)

        reasons.forEach { (command, notice) ->
            runOnIdle {
                failing = command
                board.openCleanup()
                board.cleanupChoices.deleteBranches = true
                board.confirmCleanup()
            }
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithText(notice).fetchSemanticsNodes().isNotEmpty() }
            runOnIdle { holder.dismissCleanupIssues() }
        }
    }

    @Test
    fun `a list filtered by project has no header and keeps the selection fully in view`() = runComposeUiTest {
        val many = FakeWorktreeRepository("many", (1..40).map { "/home/dev/projects/many-TASK-$it" to "feature/TASK-$it" })
        val board = uiBoard(listOf(many))
        board.updateGrouping(Grouping.BY_PROJECT)
        board.updateViewProjectFilter("many")
        show(board)
        runOnIdle { assertEquals(setOf<Any>(ListItem.WorktreeItem::class), listItems(board).map { it::class }.toSet()) }

        runOnIdle { board.select(WorktreeRef("many", many.base)) }
        repeat(30) {
            runOnIdle { board.selectNext() }
            waitForIdle()
            val branch = board.selectedWorktree!!.worktree.branch!!.substringAfterLast('/')
            val row = onAllNodes(hasText(branch, substring = true) and isFocusable()).onFirst().getBoundsInRoot()
            assertTrue(row.bottom <= 700.dp, "$branch ends at ${row.bottom}")
        }
    }

    @Test
    fun `enter goes to the selected worktree's agent only without modifiers`() = runComposeUiTest {
        val focused = mutableListOf<String>()
        val board = uiBoard(listOf(app)) { _, useCases ->
            useCases.copy(
                detectAgents = { AgentDetection.of(mapOf(loosePath to listOf(RunningAgent("claude", AgentState.BLOCKED, herdrPaneId = "w1:p1")))) },
                herdr = HerdrUseCases.NONE.copy(focusAgent = { pane -> focused += pane; Result.success(Unit) }),
            )
        }
        show(board)
        waitUntil(timeoutMillis = 5_000) { board.holder("app")!!.agents?.get(loosePath) != null }
        runOnIdle { board.select(WorktreeRef("app", loosePath)) }
        waitForIdle()
        val row = onAllNodes(hasText("loose", substring = true) and isFocusable()).onFirst()
        row.requestFocus()

        listOf(Key.MetaLeft, Key.CtrlLeft, Key.ShiftLeft, Key.AltLeft).forEach { modifier ->
            row.performKeyInput { withKeyDown(modifier) { pressKey(Key.Enter) } }
        }
        waitForIdle()
        assertTrue(focused.isEmpty())

        row.performKeyInput { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = 5_000) { focused == listOf("w1:p1") }
    }

    @Test
    fun `a row copies its launch command`() = runComposeUiTest {
        val board = uiBoard(listOf(app))
        show(board)
        runOnIdle { board.select(WorktreeRef("app", loosePath)) }
        waitForIdle()

        val row = onAllNodes(hasText("loose", substring = true) and isFocusable()).onFirst()
        row.requestFocus()
        waitForIdle()
        onAllNodesWithContentDescription(strings.copyLaunchCommand, useUnmergedTree = true).onFirst().performClick()

        waitUntil(timeoutMillis = 5_000) { board.holder("app")!!.copiedWorktreePath != null }
    }
}
