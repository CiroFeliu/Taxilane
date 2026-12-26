package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeHerdrAppClient
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.failure
import dev.taxilane.domain.FakeShellCommandExecutor.Companion.success
import dev.taxilane.domain.io.HerdrAppClient
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.HerdrAppError
import dev.taxilane.domain.model.HerdrAppSpace
import dev.taxilane.domain.model.HerdrAppTerminal
import dev.taxilane.domain.model.MainBranch
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.Worktree
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CloseHerdrAppSpacesUseCaseTest {

    private val config = ProjectConfig(
        baseRepositoryPath = "/home/dev/projects/main-repo",
        worktreesRoot = "/home/dev/projects",
        secretFiles = emptyList(),
    )
    private val path = "/home/dev/projects/TASK-123"
    private val other = "/home/dev/projects/TASK-124"
    private val removeCommand = listOf("git", "worktree", "remove", path)
    private val locked = "error: failed to delete '$path': Permission denied"

    private fun terminal(address: String, folder: String, shownAs: String? = "TASK / 1") =
        HerdrAppTerminal(address, folder, AgentState.IDLE, shownAs, "claude")

    private fun appWith(
        windowRunning: Boolean = true,
        coreRunning: Boolean = true,
        closeFailures: Map<String, Throwable> = emptyMap(),
    ) = FakeHerdrAppClient(
        coreRunning = coreRunning,
        windowRunning = windowRunning,
        terminals = listOf(terminal("t1", path), terminal("t2", "$path/app"), terminal("t3", other), terminal("t4", path, shownAs = null)),
        spaces = listOf(HerdrAppSpace("sp0", "scratch", null, emptyList()), HerdrAppSpace("sp1", "TASK-123", path, listOf("t1")), HerdrAppSpace("sp2", "TASK-124", other, listOf("t3"))),
        closeFailures = closeFailures,
    )

    private fun removal(executor: FakeShellCommandExecutor, app: HerdrAppClient) =
        RemoveWorktreeUseCase(config, executor, closeHerdrAppSpaces = CloseHerdrAppSpacesUseCase(app, recordRemoval = {}, onUnrecorded = { _, _ -> }))

    @Test
    fun `removing a worktree closes its space and the app terminals outside it`() = runTest {
        val app = appWith()

        val result = removal(FakeShellCommandExecutor { success(it) }, app)(path).getOrThrow()

        assertEquals(listOf("sp1"), app.closedSpaces)
        assertEquals(listOf("t2"), app.killed)
        assertNull(result.herdrAppFailure)
    }

    @Test
    fun `a removal by Taxilane is recorded before its folder goes so no check sees it gone unrecorded`() = runTest {
        val executor = FakeShellCommandExecutor { success(it) }
        val removedWhenRecorded = mutableListOf<Boolean>()
        val close = CloseHerdrAppSpacesUseCase(HerdrAppClient.NONE, recordRemoval = {
            removedWhenRecorded += executor.executedCommands.any { command -> command.take(3) == listOf("git", "worktree", "remove") }
        }, onUnrecorded = { _, _ -> })

        RemoveWorktreeUseCase(config, executor, closeHerdrAppSpaces = close)(path).getOrThrow()

        assertEquals(listOf(false), removedWhenRecorded)
    }

    @Test
    fun `a removal that fails is still recorded, which only keeps its branch`() = runTest {
        val recorded = mutableListOf<String>()
        val close = CloseHerdrAppSpacesUseCase(HerdrAppClient.NONE, recordRemoval = { recorded += it }, onUnrecorded = { _, _ -> })
        val executor = FakeShellCommandExecutor { if (it.take(3) == listOf("git", "worktree", "remove")) failure(it, stderr = "fatal: contains modified files") else success(it) }

        val result = RemoveWorktreeUseCase(config, executor, closeHerdrAppSpaces = close)(path)

        assertTrue(result.isFailure)
        assertEquals(listOf(path), recorded)
    }

    @Test
    fun `a removal that can't be recorded is reported and still goes ahead`() = runTest {
        val unrecorded = mutableListOf<Pair<String, String?>>()
        val close = CloseHerdrAppSpacesUseCase(
            HerdrAppClient.NONE,
            recordRemoval = { error("unwritable") },
            onUnrecorded = { removed, error -> unrecorded += removed to error.message },
        )

        val result = RemoveWorktreeUseCase(config, FakeShellCommandExecutor { success(it) }, closeHerdrAppSpaces = close)(path)

        assertTrue(result.isSuccess)
        assertEquals(listOf<Pair<String, String?>>(path to "unwritable"), unrecorded)
    }

    @Test
    fun `without the window the worktree's terminals are killed in the core`() = runTest {
        val app = appWith(windowRunning = false)

        removal(FakeShellCommandExecutor { success(it) }, app)(path).getOrThrow()

        assertTrue(app.closedSpaces.isEmpty())
        assertEquals(listOf("t1", "t2"), app.killed)
        assertEquals(0, app.spaceReads)
    }

    @Test
    fun `a space found through its terminals is closed even when its folder is elsewhere`() = runTest {
        val app = FakeHerdrAppClient(
            terminals = listOf(terminal("t1", path)),
            spaces = listOf(HerdrAppSpace("sp9", "scratch", "/home/dev/scratch", listOf("t1"))),
        )

        removal(FakeShellCommandExecutor { success(it) }, app)(path).getOrThrow()

        assertEquals(listOf("sp9"), app.closedSpaces)
    }

    @Test
    fun `a space elsewhere that also holds other terminals is kept and only the worktree's terminals are killed`() = runTest {
        val app = FakeHerdrAppClient(
            terminals = listOf(terminal("t1", path), terminal("t9", "/home/dev/scratch")),
            spaces = listOf(HerdrAppSpace("sp9", "scratch", "/home/dev/scratch", listOf("t1", "t9")), HerdrAppSpace("sp8", "empty", "/home/dev/empty", emptyList())),
        )

        removal(FakeShellCommandExecutor { success(it) }, app)(path).getOrThrow()

        assertTrue(app.closedSpaces.isEmpty())
        assertEquals(listOf("t1"), app.killed)
    }

    @Test
    fun `a folder held by the app's shells closes them and retries once`() = runTest {
        val app = appWith()
        var attempts = 0
        val executor = FakeShellCommandExecutor { command ->
            if (command == removeCommand && attempts++ == 0) failure(command, exitCode = 255, stderr = locked) else success(command)
        }

        val result = removal(executor, app)(path).getOrThrow()

        assertEquals(2, attempts)
        assertEquals(listOf("sp1"), app.closedSpaces)
        assertEquals(listOf("t2"), app.killed)
        assertNull(result.herdrAppFailure)
    }

    @Test
    fun `a failed close while retrying is a warning`() = runTest {
        val error = HerdrAppError.CommandFailed(listOf("herdr-app"), "no space")
        val app = appWith(closeFailures = mapOf("sp1" to error))
        var attempts = 0
        val executor = FakeShellCommandExecutor { command ->
            if (command == removeCommand && attempts++ == 0) failure(command, exitCode = 255, stderr = locked) else success(command)
        }

        val result = removal(executor, app)(path).getOrThrow()

        assertEquals(error, result.herdrAppFailure)
        assertEquals(listOf("t2"), app.killed)
    }

    @Test
    fun `a removal that fails leaves the app alone`() = runTest {
        val app = appWith()

        assertTrue(removal(FakeShellCommandExecutor { failure(it) }, app)(path).isFailure)

        assertTrue(app.closedSpaces.isEmpty())
        assertTrue(app.killed.isEmpty())
    }

    @Test
    fun `a failing close is a warning and the removal still succeeds`() = runTest {
        val app = appWith(closeFailures = mapOf("t2" to IllegalStateException("socket closed")))

        val result = removal(FakeShellCommandExecutor { success(it) }, app)(path).getOrThrow()

        assertEquals("socket closed", result.herdrAppFailure?.herdrAppDetail())
        assertEquals(listOf("sp1"), app.closedSpaces)
    }

    @Test
    fun `a close failing without a message is a warning with an empty detail`() = runTest {
        val app = appWith(closeFailures = mapOf("t2" to IllegalStateException()))

        val result = removal(FakeShellCommandExecutor { success(it) }, app)(path).getOrThrow()

        assertEquals("", result.herdrAppFailure?.herdrAppDetail())
    }

    @Test
    fun `the app's error detail is its message when it isn't a command failure`() {
        assertEquals(HerdrAppError.NotInstalled.message, HerdrAppError.NotInstalled.herdrAppDetail())
    }

    @Test
    fun `nothing is read or closed when the core isn't running`() = runTest {
        val app = appWith(coreRunning = false)

        val result = removal(FakeShellCommandExecutor { success(it) }, app)(path).getOrThrow()

        assertEquals(WorktreeRemoval(), result)
        assertEquals(listOf("coreRunning"), app.events)
    }

    @Test
    fun `removal without the app installed stays the same`() = runTest {
        val app = FakeHerdrAppClient(installed = false)

        val result = removal(FakeShellCommandExecutor { success(it) }, app)(path).getOrThrow()

        assertEquals(WorktreeRemoval(), result)
        assertTrue(app.events.isEmpty())
    }

    @Test
    fun `a failed lookup counts as nothing to close`() = runTest {
        val app = FakeHerdrAppClient(terminals = listOf(terminal("t1", path)), readFailure = HerdrAppError.CommandFailed(listOf("hc"), "boom"))

        assertTrue(CloseHerdrAppSpacesUseCase(app, recordRemoval = {}, onUnrecorded = { _, _ -> }).holders(listOf(path)).isEmpty())
    }

    @Test
    fun `a cancelled lookup is cancelled`() = runTest {
        val app = FakeHerdrAppClient(readFailure = CancellationException("stop"))

        assertFailsWith<CancellationException> { CloseHerdrAppSpacesUseCase(app, recordRemoval = {}, onUnrecorded = { _, _ -> }).holders(listOf(path)) }
    }

    @Test
    fun `a cancelled close is cancelled`() = runTest {
        val app = appWith(closeFailures = mapOf("sp1" to CancellationException("stop")))

        assertFailsWith<CancellationException> { CloseHerdrAppSpacesUseCase(app, recordRemoval = {}, onUnrecorded = { _, _ -> }).closeOne(HerdrAppHolders(listOf("sp1"), emptyList())) }
    }

    @Test
    fun `no paths read nothing`() = runTest {
        val app = appWith()

        assertTrue(CloseHerdrAppSpacesUseCase(app, recordRemoval = {}, onUnrecorded = { _, _ -> }).holders(emptyList()).isEmpty())
        assertTrue(app.events.isEmpty())
    }

    @Test
    fun `cleanup closes the spaces of the worktrees it removed only`() = runTest {
        val app = appWith()
        val executor = FakeShellCommandExecutor { command -> if (command == removeCommand) failure(command) else success(command) }

        val report = CleanUpWorktreesUseCase(config, executor, closeHerdrAppSpaces = CloseHerdrAppSpacesUseCase(app, recordRemoval = {}, onUnrecorded = { _, _ -> }))(
            listOf(Worktree(path = path, branch = "feature/TASK-123"), Worktree(path = other, branch = "feature/TASK-124")),
            MainBranch("develop", "origin/develop"),
            deleteBranches = false,
        ).getOrThrow()

        assertEquals(listOf(other), report.removed)
        assertEquals(listOf("sp2"), app.closedSpaces)
        assertTrue(app.killed.isEmpty())
        assertTrue(report.herdrAppFailures.isEmpty())
    }

    @Test
    fun `cleanup reports a failing close next to the removal`() = runTest {
        val error = HerdrAppError.CommandFailed(listOf("herdr-app"), "no space")
        val app = appWith(closeFailures = mapOf("sp1" to error))

        val report = CleanUpWorktreesUseCase(config, FakeShellCommandExecutor { success(it) }, closeHerdrAppSpaces = CloseHerdrAppSpacesUseCase(app, recordRemoval = {}, onUnrecorded = { _, _ -> }))(
            listOf(Worktree(path = path, branch = "feature/TASK-123")),
            MainBranch("develop", "origin/develop"),
            deleteBranches = false,
        ).getOrThrow()

        assertEquals(listOf(CleanupFailure(path, error)), report.herdrAppFailures)
    }

    @Test
    fun `cleanup that closes the app's shells to free a folder doesn't close them again`() = runTest {
        val app = appWith()
        var attempts = 0
        val executor = FakeShellCommandExecutor { command ->
            if (command == removeCommand && attempts++ == 0) failure(command, exitCode = 255, stderr = locked) else success(command)
        }

        val report = CleanUpWorktreesUseCase(config, executor, closeHerdrAppSpaces = CloseHerdrAppSpacesUseCase(app, recordRemoval = {}, onUnrecorded = { _, _ -> }))(
            listOf(Worktree(path = path, branch = "feature/TASK-123")),
            MainBranch("develop", "origin/develop"),
            deleteBranches = false,
        ).getOrThrow()

        assertEquals(listOf(path), report.removed)
        assertEquals(listOf("sp1"), app.closedSpaces)
    }

    @Test
    fun `cleanup reports a failed close while freeing a folder`() = runTest {
        val error = HerdrAppError.CommandFailed(listOf("herdr-app"), "no space")
        val app = appWith(closeFailures = mapOf("sp1" to error))
        var attempts = 0
        val executor = FakeShellCommandExecutor { command ->
            if (command == removeCommand && attempts++ == 0) failure(command, exitCode = 255, stderr = locked) else success(command)
        }

        val report = CleanUpWorktreesUseCase(config, executor, closeHerdrAppSpaces = CloseHerdrAppSpacesUseCase(app, recordRemoval = {}, onUnrecorded = { _, _ -> }))(
            listOf(Worktree(path = path, branch = "feature/TASK-123")),
            MainBranch("develop", "origin/develop"),
            deleteBranches = false,
        ).getOrThrow()

        assertEquals(listOf(CleanupFailure(path, error)), report.herdrAppFailures)
        assertEquals(1, app.events.count { it == "closeSpace sp1" })
    }

    @Test
    fun `a space in the worktree that also runs another worktree's terminal is kept and only the worktree's terminals are killed`() = runTest {
        val app = FakeHerdrAppClient(
            terminals = listOf(terminal("t1", path), terminal("t3", other)),
            spaces = listOf(HerdrAppSpace("sp1", "TASK-123", path, listOf("t1", "t3"))),
        )

        removal(FakeShellCommandExecutor { success(it) }, app)(path).getOrThrow()

        assertTrue(app.closedSpaces.isEmpty())
        assertEquals(listOf("t1"), app.killed)
    }
}
