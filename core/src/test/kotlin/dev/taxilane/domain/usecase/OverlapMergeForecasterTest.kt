package dev.taxilane.domain.usecase

import dev.taxilane.domain.HangingShellCommandExecutor
import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.model.MergeForecast
import dev.taxilane.domain.model.OverlapPair
import dev.taxilane.domain.model.OverlapWorktree
import dev.taxilane.domain.model.OverlappingFile
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class OverlapMergeForecasterTest {

    private val repository = "/home/dev/projects/main-repo"
    private val first = OverlapWorktree("/home/dev/projects/TASK-1", "feature/TASK-1", "develop")
    private val second = OverlapWorktree("/home/dev/projects/TASK-2", "feature/TASK-2", "develop")
    private val third = OverlapWorktree("/home/dev/projects/TASK-3", "feature/TASK-3", "develop")
    private val memory = InMemoryFileManager().apply {
        listOf(first, second, third).forEach { writeText("${it.path}/index", "index") }
    }

    private fun git(
        version: String = "git version 2.38.0",
        hangs: (List<String>) -> Boolean = { false },
        failure: (List<String>, String?) -> CommandResult? = { _, _ -> null },
    ) = HangingShellCommandExecutor(hangs, responder = { command, directory ->
        failure(command, directory) ?: CommandResult(command, if ("--get" in command) 1 else 0, answer(command, directory, version), "")
    })

    private fun answer(command: List<String>, directory: String?, version: String): String = when {
        "--version" in command -> version
        "--show-object-format" in command -> "sha1\n$repository/.git/objects\n$repository/.git/shallow"
        "--git-path" in command -> "$directory/index"
        "check-attr" in command -> command.drop(5).joinToString("") { "$it\u0000merge\u0000unspecified\u0000" }
        "commit-tree" in command -> "commit-of-$directory"
        "merge-tree" in command -> "tree\u0000"
        "diff-tree" in command -> ":100644 100644 1111 2222 M\u0000a.kt\u0000"
        else -> ""
    }

    private suspend fun forecast(
        executor: ShellCommandExecutor,
        files: FileManager = memory,
        shared: Map<String, List<OverlapWorktree>> = mapOf("a.kt" to listOf(first, second)),
    ): List<OverlappingFile> = OverlapMergeForecaster(repository, executor, files)(shared, targetPath = null)

    private fun temporaryFolders(): List<String> = memory.listNames("/tmp").orEmpty()

    @Test
    fun `nothing runs when no file is shared`() = runTest {
        val executor = git()

        assertEquals(emptyList(), forecast(executor, shared = emptyMap()))
        assertEquals(emptyList(), executor.executedCommands)
    }

    @Test
    fun `an older Git copies nothing`() = runTest {
        val executor = git("git version 2.37.9")

        assertEquals(MergeForecast.GitTooOld("2.38"), forecast(executor).single().merge)
        assertEquals(listOf(listOf("git", "--version")), executor.executedCommands)
    }

    @Test
    fun `a Git whose version can't be read isn't taken for an older one`() = runTest {
        val unexpected = git("unexpected\n")
        val failing = git(failure = { command, _ -> if ("--version" in command) CommandResult(command, 1, "", "git: broken wrapper") else null })

        assertEquals(MergeForecast.Failed("can't read Git's version from 'unexpected'"), forecast(unexpected).single().merge)
        assertEquals(MergeForecast.Failed("git: broken wrapper"), forecast(failing).single().merge)
        listOf(unexpected, failing).forEach { assertEquals(listOf(listOf("git", "--version")), it.executedCommands) }
    }

    @Test
    fun `a worktree that can't be read only affects its pairs`() = runTest {
        val executor = git(failure = { command, directory ->
            if ("add" in command && directory == third.path) CommandResult(command, 128, "", "error: open: Permission denied\nfatal: adding files failed") else null
        })

        val file = forecast(executor, shared = mapOf("a.kt" to listOf(first, second, third))).single()

        val unreadable = MergeForecast.Failed("error: open: Permission denied")
        assertEquals(listOf(MergeForecast.Clean, unreadable, unreadable), file.pairs.map { it.merge })
        assertEquals(unreadable, file.merge)
        assertEquals(emptyList(), temporaryFolders())
    }

    @Test
    fun `a missing index can't be told`() = runTest {
        memory.deleteFile("${second.path}/index")

        assertEquals(MergeForecast.Failed("${second.path}/index does not exist"), forecast(git()).single().merge)
        assertEquals(emptyList(), temporaryFolders())
    }

    @Test
    fun `a merge that fails or takes too long can't be told`() = runTest {
        val failing = git(failure = { command, _ -> if ("merge-tree" in command) CommandResult(command, 128, "", "") else null })
        assertEquals(MergeForecast.Failed("exit code 128"), forecast(failing).single().merge)

        val hanging = git(hangs = { "merge-tree" in it })
        val timedOut = assertIs<MergeForecast.Failed>(forecast(hanging).single().merge)
        assertTrue("did not finish" in timedOut.detail, timedOut.detail)
        assertEquals(emptyList(), temporaryFolders())
    }

    @Test
    fun `without a temporary directory it can't be told`() = runTest {
        fun failingWith(error: IOException) = object : FileManager by memory {
            override fun createTemporaryDirectory(prefix: String): String = throw error
        }

        assertEquals(MergeForecast.Failed("No space left"), forecast(git(), failingWith(IOException("No space left"))).single().merge)
        assertEquals(MergeForecast.Failed("java.io.IOException"), forecast(git(), failingWith(IOException())).single().merge)
    }

    @Test
    fun `a temporary directory that can't be deleted doesn't lose the answer`() = runTest {
        val locked = object : FileManager by memory {
            override fun deleteRecursively(path: String) = throw IOException("in use")
        }

        assertEquals(MergeForecast.Clean, forecast(git(), locked).single().merge)
    }

    @Test
    fun `the paths of a worktree are asked in batches`() = runTest {
        val executor = git()
        val shared = (1..150).associate { "file$it.kt" to listOf(first, second) }

        assertTrue(forecast(executor, shared = shared).all { it.merge == MergeForecast.Clean })
        assertEquals(4, executor.executedCommands.count { "check-attr" in it })
    }

    @Test
    fun `no command writes an index or objects outside the temporary directory`() = runTest {
        val executor = git()

        forecast(executor)

        val writing = executor.executedCommands.filter { command -> listOf("add", "write-tree", "commit-tree").any { it in command } }
        assertEquals(6, writing.size)
        assertFalse(writing.any { command -> command.none { it.startsWith("core.hooksPath=/tmp/") } }, writing.toString())
    }

    @Test
    fun `a file is as bad as its worst pair`() {
        fun file(vararg merges: MergeForecast) = OverlappingFile("a.kt", listOf(first, second), merges.map { OverlapPair(first, second, it) }).merge
        val unknown = MergeForecast.MovedOnOneSide

        assertEquals(MergeForecast.Conflict, file(MergeForecast.Clean, unknown, MergeForecast.Conflict))
        assertEquals(unknown, file(MergeForecast.Clean, unknown))
        assertEquals(MergeForecast.Clean, file(MergeForecast.Clean, MergeForecast.Clean))
    }
}
