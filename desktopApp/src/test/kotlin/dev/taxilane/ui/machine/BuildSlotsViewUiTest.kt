package dev.taxilane.ui.machine

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.taxilane.MachineUseCases
import dev.taxilane.domain.model.BuildSize
import dev.taxilane.domain.model.BuildSlot
import dev.taxilane.domain.model.BuildTurnState
import dev.taxilane.domain.model.ProcessIdentity
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.ResourceSettings
import dev.taxilane.domain.model.WaitTicket
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.toLocalClockTime
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.i18n.LocalStrings
import dev.taxilane.ui.i18n.SpanishStrings
import dev.taxilane.ui.i18n.Strings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class BuildSlotsViewUiTest {

    private val project = Project(
        id = "api",
        name = "api",
        config = ProjectConfig(baseRepositoryPath = "/home/dev/projects/api", worktreesRoot = "/home/dev/projects", secretFiles = emptyList()),
    )
    private val firstPath = "/home/dev/projects/api-TASK-1"
    private val secondPath = "/home/dev/projects/api-TASK-2"
    private val waiterPath = "/home/dev/projects/api-TASK-3"
    private val startedAt = Instant.parse("2026-01-05T14:00:00Z")
    private val waitingSince = Instant.parse("2026-01-05T14:03:00Z")

    private fun build(id: String, path: String, command: String) =
        BuildSlot(id, "/home/dev/projects/api/.git/worktrees/${path.substringAfterLast('/')}", path, command, startedAt.toEpochMilli(), ProcessIdentity(1, 1))

    private var turn = BuildTurnState(
        limit = 2,
        running = listOf(build("a", firstPath, "./gradlew test"), build("b", secondPath, "xcodebuild test")),
        waiting = listOf(WaitTicket("t", "/home/dev/projects/api/.git/worktrees/api-TASK-3", waiterPath, ProcessIdentity(5, 1), waitingSince.toEpochMilli())),
    )

    private fun machine() = MachineResources(
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        useCases = useCases(),
        projects = {
            listOf(MachineProject(project, listOf(Worktree(firstPath, "feature/TASK-1"), Worktree(secondPath, "feature/TASK-2"), Worktree(waiterPath, "feature/TASK-3")), emptySet()))
        },
        pathExists = { true },
    )

    @Test
    fun `the view lists the running builds and the waiters and opens a build's worktree`() = runComposeUiTest {
        val machine = machine()
        runBlocking { machine.buildTurn.refresh() }
        val opened = mutableListOf<Pair<String, String>>()
        setContent { MaterialTheme { BuildSlotsView(machine) { projectId, path -> opened += projectId to path } } }

        onNodeWithText("The capacity profile in Preferences gives 2 build slots.").assertIsDisplayed()
        onNodeWithText("./gradlew test").assertIsDisplayed()
        onNodeWithText("xcodebuild test").assertIsDisplayed()
        onAllNodesWithText("Running since ${startedAt.toLocalClockTime()}")[0].assertIsDisplayed()
        onNodeWithText("1.").assertIsDisplayed()
        onNodeWithText("api · api-TASK-3").assertIsDisplayed()
        onNodeWithText("Waiting since ${waitingSince.toLocalClockTime()}").assertIsDisplayed()
        onNodeWithText("api · api-TASK-1").performClick()

        assertEquals(listOf("api" to firstPath), opened)
    }

    @Test
    fun `the view follows builds ending from the command line`() = runComposeUiTest {
        val machine = machine()
        runBlocking { machine.buildTurn.refresh() }
        setContent { MaterialTheme { BuildSlotsView(machine) { _, _ -> } } }
        onNodeWithText("./gradlew test").assertIsDisplayed()

        turn = BuildTurnState(limit = null, running = emptyList(), waiting = emptyList())
        runBlocking { machine.buildTurn.refresh() }

        waitUntil { onAllNodesWithText("No build is running.").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("The capacity profile in Preferences sets no build limit.").assertIsDisplayed()
    }

    @Test
    fun `small builds and waiters are marked in English and Spanish`() = runComposeUiTest {
        turn = turn.copy(
            running = turn.running.map { if (it.id == "a") it.copy(size = BuildSize.SMALL) else it },
            waiting = turn.waiting.map { it.copy(request = BuildSize.SMALL.key) },
        )
        val machine = machine()
        runBlocking { machine.buildTurn.refresh() }
        var strings by mutableStateOf<Strings>(EnglishStrings)
        setContent {
            CompositionLocalProvider(LocalStrings provides strings) { MaterialTheme { BuildSlotsView(machine) { _, _ -> } } }
        }

        onAllNodesWithText("small build").assertCountEquals(2)
        onNodeWithText("takes half a slot", substring = true).assertIsDisplayed()

        strings = SpanishStrings

        onAllNodesWithText("build pequeño").assertCountEquals(2)
        onNodeWithText("ocupa medio hueco", substring = true).assertIsDisplayed()
    }

    @Test
    fun `one slot is named in the singular`() = runComposeUiTest {
        turn = BuildTurnState(limit = 1, running = emptyList(), waiting = emptyList())
        val machine = machine()
        runBlocking { machine.buildTurn.refresh() }
        setContent { MaterialTheme { BuildSlotsView(machine) { _, _ -> } } }

        onNodeWithText("The capacity profile in Preferences gives 1 build slot.").assertIsDisplayed()
    }

    private fun useCases(): MachineUseCases {
        val unused = IllegalStateException("not used")
        return machineUseCases { fake ->
            fake.listDaemons = { Result.failure(unused) }
            fake.stopDaemons = { Result.failure(unused) }
            fake.listDerivedData = { Result.failure(unused) }
            fake.measureDerivedData = { _, _ -> emptyFlow() }
            fake.measureCompilationCache = { Result.failure(unused) }
            fake.deleteOrphanedDerivedData = { Result.failure(unused) }
            fake.readEmulatorStates = { _, _ -> Result.failure(unused) }
            fake.readRunningEmulators = { Result.failure(unused) }
            fake.startEmulator = { _, _ -> Result.failure(unused) }
            fake.readPool = { _, _, _, _ -> Result.failure(unused) }
            fake.trimGradleDaemons = { Result.failure(unused) }
            fake.resourceSettings = { ResourceSettings() }
            fake.stopEmulator = { _, _ -> Result.failure(unused) }
            fake.stopEmulatorSerials = { _, _ -> Result.failure(unused) }
            fake.readSimulatorStates = { _, _ -> Result.failure(unused) }
            fake.startSimulator = { _, _ -> Result.failure(unused) }
            fake.stopSimulator = { _, _ -> Result.failure(unused) }
            fake.readSimulatorOrphans = { Result.failure(unused) }
            fake.deleteSimulators = { Result.failure(unused) }
            fake.readBuildTurn = { Result.success(turn) }
        }
    }

    @Test
    fun `before the turn is read only its explanation is shown`() = runComposeUiTest {
        setContent { MaterialTheme { BuildSlotsView(machine()) { _, _ -> } } }

        onAllNodesWithText("No build is running.").assertCountEquals(0)
    }
}
