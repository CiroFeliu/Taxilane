package dev.taxilane.domain.usecase

import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.model.CheckState
import dev.taxilane.domain.model.InstallationFinding
import dev.taxilane.domain.model.MultirepoProblem
import dev.taxilane.domain.model.MultirepoUnavailability
import dev.taxilane.domain.model.WorktreeError
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration

class MultirepoReadFailureTest {

    private val world = MultirepoTestWorld()

    private class FailingAt(
        private val git: ShellCommandExecutor,
        private val directory: String,
        private val failure: (List<String>, Duration) -> Exception,
    ) : ShellCommandExecutor by git {
        override suspend fun executeWithin(
            command: List<String>,
            timeout: Duration,
            workingDirectory: String?,
            environment: Map<String, String>,
        ): CommandResult {
            if (workingDirectory == directory) throw failure(command, timeout)
            return git.executeWithin(command, timeout, workingDirectory, environment)
        }
    }

    private fun resolverTimingOutAt(directory: String) =
        ResolveMultirepoUseCase(world.source, FailingAt(world.git, directory, CommandExecutionException::TimedOut), world.fileManager)

    @Test
    fun `a timeout reading a repository isn't reported as an invalid multirepo`() = runTest {
        assertIs<CommandExecutionException.TimedOut>(resolverTimingOutAt(world.appBase).at(world.folder).exceptionOrNull())
    }

    @Test
    fun `a timeout looking for an enclosing repository isn't taken as none`() = runTest {
        assertIs<CommandExecutionException.TimedOut>(resolverTimingOutAt(world.folder).at(world.folder).exceptionOrNull())
    }

    @Test
    fun `the listing reports a timeout as a failed read, not as an invalid declaration`() = runTest {
        val listing = resolverTimingOutAt(world.folder).listing()

        assertTrue(listing.available.isEmpty())
        val reason = assertIs<MultirepoUnavailability.ReadFailed>(listing.unavailable.single().reason)
        assertTrue(reason.detail.startsWith("The command did not finish within"))
    }

    @Test
    fun `the listing waits for a stuck multirepo a limited time and still lists the others`() = runTest {
        val stuck = listOf("/home/dev/projects/stuck", "/home/dev/projects/frozen")
        stuck.forEach { world.source.declarations[it] = world.declaration }
        world.source.known += stuck
        val hanging = object : ShellCommandExecutor by world.git {
            override suspend fun executeWithin(
                command: List<String>,
                timeout: Duration,
                workingDirectory: String?,
                environment: Map<String, String>,
            ): CommandResult = if (workingDirectory in stuck) awaitCancellation() else world.git.executeWithin(command, timeout, workingDirectory, environment)
        }

        val listing = ResolveMultirepoUseCase(world.source, hanging, world.fileManager).listing()

        assertEquals(listOf(world.folder), listing.available.map { it.folder })
        assertEquals(stuck, listing.unavailable.map { it.folder })
        listing.unavailable.forEach { assertIs<MultirepoUnavailability.ReadFailed>(it.reason) }
        assertEquals(CommandTimeouts.LISTING.inWholeMilliseconds, currentTime)
    }

    @Test
    fun `the check warns when looking for an enclosing repository times out`() = runTest {
        val check = CheckMultireposUseCase(world.source, resolverTimingOutAt(world.folder), DetectGroupsUseCase(world.git), world.projects)().single()

        assertEquals(CheckState.WARNING, check.state)
        assertIs<MultirepoProblem.ReadFailed>((check.finding as InstallationFinding.MultirepoCheck).problems.single())
    }

    @Test
    fun `the check doesn't report a repository that timed out as missing`() = runTest {
        val checks = CheckMultireposUseCase(world.source, resolverTimingOutAt(world.appBase), DetectGroupsUseCase(world.git), world.projects)()

        val problems = (checks.single().finding as InstallationFinding.MultirepoCheck).problems
        assertTrue(problems.none { it is MultirepoProblem.RepositoryMissing }, problems.toString())
        assertEquals("app", (problems.single() as MultirepoProblem.ListingFailed).alias)
    }

    @Test
    fun `a declared path that is a file isn't a Git repository`() = runTest {
        val error = resolverThatCantStartGitAt(world.appBase, world.fileManager).at(world.folder).exceptionOrNull()

        assertTrue(assertIs<WorktreeError.InvalidMultirepo>(error).detail.startsWith("repository 'app'"))
    }

    @Test
    fun `Git that can't start in a folder is a failed read`() = runTest {
        val folders = listOf(world.folder, world.appBase, world.apiBase, world.docsBase)
        val fileManager = InMemoryFileManager().apply { folders.forEach { writeText("$it/README.md", "") } }

        val error = resolverThatCantStartGitAt(world.appBase, fileManager).at(world.folder).exceptionOrNull()

        assertIs<CommandExecutionException>(error)
    }

    @Test
    fun `an unexpected failure isn't taken as no repository`() = runTest {
        val failing = FailingAt(world.git, world.appBase) { _, _ -> IllegalStateException("boom") }

        assertIs<IllegalStateException>(ResolveMultirepoUseCase(world.source, failing, world.fileManager).at(world.folder).exceptionOrNull())
    }

    @Test
    fun `a bare repository isn't a usable declared repository`() = runTest {
        val bare = object : ShellCommandExecutor by world.git {
            override suspend fun executeWithin(
                command: List<String>,
                timeout: Duration,
                workingDirectory: String?,
                environment: Map<String, String>,
            ): CommandResult =
                if (workingDirectory == world.appBase) CommandResult(command, 0, "${world.appBase}\ntrue\n", "")
                else world.git.executeWithin(command, timeout, workingDirectory, environment)
        }

        val error = ResolveMultirepoUseCase(world.source, bare, world.fileManager).at(world.folder).exceptionOrNull()

        assertTrue(assertIs<WorktreeError.InvalidMultirepo>(error).detail.startsWith("repository 'app'"))
    }

    @Test
    fun `the listing gives the reason a declaration can't be opened, when there is one`() = runTest {
        val path = "${world.folder}/.taxilane-multirepo.json"

        val details = listOf("permission denied", null).map { reason ->
            world.source.unreadable[world.folder] = WorktreeError.LocalFileUnreadable(path, reason)
            world.resolver.listing().unavailable.single().reason
        }

        assertEquals(listOf(MultirepoUnavailability.ReadFailed("permission denied"), MultirepoUnavailability.ReadFailed("")), details)
    }

    private fun resolverThatCantStartGitAt(directory: String, fileManager: FileManager) = ResolveMultirepoUseCase(
        world.source,
        FailingAt(world.git, directory) { command, _ -> CommandExecutionException(command, IOException("Not a directory")) },
        fileManager,
    )
}
