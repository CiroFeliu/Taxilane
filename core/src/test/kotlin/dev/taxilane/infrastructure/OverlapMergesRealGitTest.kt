package dev.taxilane.infrastructure

import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.model.MergeForecast
import dev.taxilane.domain.model.OverlappingFile
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.usecase.ReadWorktreeOverlapUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeFalse
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import java.time.Instant
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteExisting
import kotlin.io.path.isRegularFile
import kotlin.io.path.moveTo
import kotlin.io.path.readBytes
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class OverlapMergesRealGitTest {

    private val folder: Path = createTempDirectory("overlap-merges").toRealPath()
    private val repository: Path = folder.resolve("repo")
    private val processes = ProcessBuilderShellCommandExecutor(path = null)
    private val environment = mapOf(
        "GIT_CONFIG_GLOBAL" to Files.createFile(folder.resolve("empty-gitconfig")).toString(),
        "GIT_CONFIG_NOSYSTEM" to "1",
        "GIT_AUTHOR_NAME" to "Test",
        "GIT_AUTHOR_EMAIL" to "test@example.com",
        "GIT_COMMITTER_NAME" to "Test",
        "GIT_COMMITTER_EMAIL" to "test@example.com",
    )
    private val isolated = object : ShellCommandExecutor by processes {
        override suspend fun executeWithin(
            command: List<String>,
            timeout: Duration,
            workingDirectory: String?,
            environment: Map<String, String>,
        ): CommandResult = processes.executeWithin(command, timeout, workingDirectory, this@OverlapMergesRealGitTest.environment + environment)
    }
    private val temporaryFolders = mutableListOf<String>()
    private val files = object : FileManager by NioFileManager() {
        override fun createTemporaryDirectory(prefix: String): String =
            NioFileManager().createTemporaryDirectory(prefix).also { temporaryFolders += it }
    }

    init {
        Files.createDirectories(repository)
        git(repository, "init", "--quiet", "--initial-branch", "develop")
        write(repository, "app.txt", lines())
        commit(repository, "initial")
    }

    @AfterTest
    fun deleteFolder() {
        NioFileManager().deleteRecursively(folder.toString())
        assertTrue(temporaryFolders.none { Files.exists(Path.of(it)) }, temporaryFolders.toString())
    }

    private fun git(directory: Path, vararg args: String): String {
        val result = runBlocking { isolated.executeWithin(listOf("git", *args), 30.seconds, directory.toString()) }
        assertTrue(result.isSuccess, "git ${args.joinToString(" ")}: ${result.stderr}")
        return result.stdout
    }

    private fun lines(vararg edits: Pair<Int, String>): String = (1..20).joinToString("\n") { edits.toMap()[it] ?: "line $it" }

    private fun write(directory: Path, file: String, content: String) {
        directory.resolve(file).writeText("$content\n")
    }

    private fun commit(directory: Path, message: String) {
        git(directory, "add", "--all")
        git(directory, "commit", "--quiet", "--allow-empty", "-m", message)
    }

    private fun worktree(name: String, start: String = "develop"): Path =
        folder.resolve(name).also { git(repository, "worktree", "add", "--quiet", "-b", name, it.toString(), start) }

    private fun attributes(content: String) {
        val attributes = repository.resolve(".git/info/attributes")
        Files.createDirectories(attributes.parent)
        attributes.writeText("$content\n")
    }

    private fun overlap(vararg worktrees: Path, target: Path? = null, base: Path = repository): Map<String, OverlappingFile> {
        val config = ProjectConfig(baseRepositoryPath = base.toString(), worktreesRoot = folder.toString(), secretFiles = emptyList(), mainBranch = "develop")
        val read = ReadWorktreeOverlapUseCase(config, isolated, FakeRepositoryProvisioningSource(), files)
        val models = worktrees.map { Worktree(it.toString(), it.fileName.toString()) }
        val overlap = runBlocking { read(models, models.firstOrNull { it.path == target?.toString() }) }.getOrThrow()
        assertEquals(emptyList(), overlap.skipped)
        return overlap.files.associateBy { it.path }
    }

    private fun forecasts(vararg worktrees: Path): Map<String, MergeForecast> = overlap(*worktrees).mapValues { it.value.merge }

    private fun contentOf(vararg roots: Path): Map<String, List<Byte>> = roots.flatMap { root ->
        Files.walk(root).use { paths -> paths.filter { it.isRegularFile() }.toList() }
    }.associate { it.toString() to it.readBytes().toList() }

    @Test
    fun `commits on the same line conflict and on distant lines don't`() {
        val first = worktree("first")
        val second = worktree("second")
        write(repository, "other.txt", lines())
        commit(repository, "other")
        listOf(first, second).forEach { git(it, "merge", "--quiet", "develop") }
        write(first, "app.txt", lines(2 to "first"))
        write(first, "other.txt", lines(2 to "first"))
        commit(first, "first")
        write(second, "app.txt", lines(2 to "second"))
        write(second, "other.txt", lines(18 to "second"))
        commit(second, "second")

        assertEquals(mapOf("app.txt" to MergeForecast.Conflict, "other.txt" to MergeForecast.Clean), forecasts(first, second))
    }

    @Test
    fun `uncommitted, staged and new files count`() {
        val first = worktree("first")
        val second = worktree("second")
        write(first, "app.txt", lines(2 to "first"))
        write(first, "new file.txt", "first")
        write(first, "staged.txt", "first")
        git(first, "add", "staged.txt")
        write(second, "app.txt", lines(2 to "second"))
        write(second, "new file.txt", "second")
        write(second, "staged.txt", "first")
        commit(second, "second")

        assertEquals(
            mapOf("app.txt" to MergeForecast.Conflict, "new file.txt" to MergeForecast.Conflict, "staged.txt" to MergeForecast.Clean),
            forecasts(first, second),
        )
    }

    @Test
    fun `a file one worktree deletes and another edits conflicts`() {
        val first = worktree("first")
        val second = worktree("second")
        first.resolve("app.txt").deleteExisting()
        write(second, "app.txt", lines(2 to "second"))

        assertEquals(mapOf<String, MergeForecast>("app.txt" to MergeForecast.Conflict), forecasts(first, second))
    }

    @Test
    fun `each pair of worktrees has its own answer and a target only looks at its own`() {
        val first = worktree("first")
        val second = worktree("second")
        val third = worktree("third")
        write(first, "app.txt", lines(18 to "first"))
        write(second, "app.txt", lines(2 to "second"))
        write(third, "app.txt", lines(2 to "third"))

        val everything = overlap(first, second, third).getValue("app.txt")
        assertEquals(MergeForecast.Conflict, everything.merge)
        assertEquals(
            listOf("first" to "second" to MergeForecast.Clean, "first" to "third" to MergeForecast.Clean, "second" to "third" to MergeForecast.Conflict),
            everything.pairs.map { it.first.branch to it.second.branch to it.merge },
        )
        val scoped = overlap(first, second, third, target = first).getValue("app.txt")
        assertEquals(MergeForecast.Clean, scoped.merge)
        assertEquals(listOf("second", "third"), scoped.pairs.map { it.second.branch })
    }

    @Test
    fun `a rename follows the file and a conflict in it can't be told apart`() {
        val first = worktree("first")
        val second = worktree("second")
        first.resolve("app.txt").moveTo(first.resolve("moved.txt"))
        write(second, "app.txt", lines(2 to "second"))
        assertEquals(mapOf<String, MergeForecast>("app.txt" to MergeForecast.Clean), forecasts(first, second))

        write(first, "moved.txt", lines(2 to "first"))
        assertEquals(mapOf<String, MergeForecast>("app.txt" to MergeForecast.MovedOnOneSide), forecasts(first, second))
    }

    @Test
    fun `a merge driver decides unless both sides hold the same content, wherever it is set`() {
        val first = worktree("first")
        val second = worktree("second")
        write(first, "app.txt", lines(2 to "first"))
        write(second, "app.txt", lines(2 to "second"))
        git(repository, "config", "merge.keep.driver", "touch ${folder.resolve("driver-ran")}")
        fun forecast() = forecasts(first, second)["app.txt"]

        attributes("app.txt merge=union")
        assertEquals(MergeForecast.MergeDriver("union"), forecast())
        attributes("app.txt merge=keep")
        assertEquals(MergeForecast.MergeDriver("keep"), forecast())
        attributes("app.txt merge")
        assertEquals(MergeForecast.Conflict, forecast())
        attributes("")
        git(repository, "config", "merge.default", "keep")
        assertEquals(MergeForecast.MergeDriver("keep"), forecast())
        write(second, "app.txt", lines(2 to "first"))
        assertEquals(MergeForecast.Clean, forecast())
        git(repository, "config", "--unset", "merge.default")
        write(second, "app.txt", lines(2 to "second"))
        write(second, ".gitattributes", "app.txt merge=union")
        assertEquals(MergeForecast.MergeDriver("union"), forecast())
        assertFalse(Files.exists(folder.resolve("driver-ran")))
    }

    @Test
    fun `files Git doesn't merge conflict whatever their lines`() {
        val first = worktree("first")
        val second = worktree("second")
        write(first, "app.txt", lines(2 to "first"))
        write(second, "app.txt", lines(18 to "second"))

        listOf("-merge", "binary", "merge=binary").forEach { attribute ->
            attributes("app.txt $attribute")
            assertEquals(MergeForecast.Conflict, forecasts(first, second)["app.txt"], attribute)
        }
    }

    @Test
    fun `a file renamed in one worktree and deleted in the other can't be told`() {
        val first = worktree("first")
        val second = worktree("second")
        first.resolve("app.txt").moveTo(first.resolve("moved.txt"))
        second.resolve("app.txt").deleteExisting()
        assertEquals(mapOf<String, MergeForecast>("app.txt" to MergeForecast.MovedOnOneSide), forecasts(first, second))

        first.resolve("moved.txt").deleteExisting()
        assertEquals(mapOf<String, MergeForecast>("app.txt" to MergeForecast.Clean), forecasts(first, second))
    }

    @Test
    fun `a renamed file Git doesn't merge can't be told`() {
        val first = worktree("first")
        val second = worktree("second")
        attributes("*.txt -merge")
        first.resolve("app.txt").moveTo(first.resolve("moved.txt"))
        write(first, "moved.txt", lines(2 to "first"))
        write(second, "app.txt", lines(18 to "second"))

        assertEquals(mapOf<String, MergeForecast>("app.txt" to MergeForecast.MovedOnOneSide), forecasts(first, second))
    }

    @Test
    fun `a file with a driver that one worktree deletes and the other edits conflicts`() {
        val first = worktree("first")
        val second = worktree("second")
        attributes("app.txt merge=union")
        first.resolve("app.txt").deleteExisting()
        write(second, "app.txt", lines(2 to "second"))

        assertEquals(mapOf<String, MergeForecast>("app.txt" to MergeForecast.Conflict), forecasts(first, second))
    }

    @Test
    fun `a worktree stacked on another merges cleanly whatever the attribute`() {
        val first = worktree("first")
        write(first, "app.txt", lines(2 to "first"))
        commit(first, "first")
        val second = worktree("second", start = "first")
        write(second, "app.txt", lines(2 to "second"))

        listOf("-merge", "merge=union").forEach { attribute ->
            attributes("app.txt $attribute")
            assertEquals(mapOf<String, MergeForecast>("app.txt" to MergeForecast.Clean), forecasts(first, second), attribute)
        }
    }

    @Test
    fun `a new file outside a sparse checkout doesn't hide the answer`() {
        val first = worktree("first")
        val second = worktree("second")
        git(first, "sparse-checkout", "set", "inside")
        Files.createDirectories(first.resolve("outside"))
        write(first, "outside/new.txt", "new")
        write(first, "app.txt", lines(2 to "first"))
        write(second, "app.txt", lines(2 to "second"))

        assertEquals(MergeForecast.Conflict, forecasts(first, second)["app.txt"])
    }

    @Test
    fun `a nested repository at different commits conflicts`() {
        val worktrees = listOf(worktree("first"), worktree("second"))
        worktrees.forEach { worktree ->
            val nested = Files.createDirectories(worktree.resolve("nested"))
            git(nested, "init", "--quiet")
            write(nested, "file.txt", worktree.fileName.toString())
            commit(nested, "nested")
        }

        assertEquals(mapOf<String, MergeForecast>("nested/" to MergeForecast.Conflict), forecasts(*worktrees.toTypedArray()))
    }

    @Test
    fun `worktrees that left the base at different commits are compared`() {
        val first = worktree("first")
        write(repository, "later.txt", "later")
        commit(repository, "later")
        val second = worktree("second")
        write(first, "app.txt", lines(2 to "first"))
        write(second, "app.txt", lines(18 to "second"))

        assertEquals(mapOf<String, MergeForecast>("app.txt" to MergeForecast.Clean), forecasts(first, second))
    }

    @Test
    fun `a shallow clone is compared within its history`() {
        write(repository, "app.txt", lines(20 to "develop"))
        commit(repository, "second commit")
        val clone = folder.resolve("clone")
        git(folder, "clone", "--quiet", "--depth", "1", repository.toUri().toString(), clone.toString())
        val worktrees = listOf("first", "second").map { name ->
            folder.resolve(name).also { git(clone, "worktree", "add", "--quiet", "-b", name, it.toString(), "develop") }
        }
        worktrees.forEach { write(it, "app.txt", lines(2 to it.fileName.toString(), 20 to "develop")) }

        assertEquals(MergeForecast.Conflict, overlap(*worktrees.toTypedArray(), base = clone).getValue("app.txt").merge)
    }

    @Test
    fun `a merge that Git refuses can't be told`() {
        val first = worktree("first")
        val second = worktree("second")
        git(second, "switch", "--quiet", "--orphan", "unrelated")
        write(second, "app.txt", lines(2 to "unrelated"))
        commit(second, "unrelated")
        git(repository, "branch", "unrelated-base", "unrelated")
        git(repository, "config", "branch.second.gh-merge-base", "unrelated-base")
        write(first, "app.txt", lines(2 to "first"))
        write(second, "app.txt", lines(2 to "second"))

        val forecast = assertIs<MergeForecast.Failed>(forecasts(first, second)["app.txt"])
        assertTrue("unrelated histories" in forecast.detail, forecast.detail)
    }

    @Test
    fun `nothing changes in the repository or its worktrees and no hook runs`() {
        val first = worktree("first")
        val second = worktree("second")
        write(first, "app.txt", lines(2 to "first"))
        write(first, "new.txt", "first")
        write(second, "app.txt", lines(2 to "second"))
        val hook = repository.resolve(".git/hooks/post-index-change")
        Files.createDirectories(hook.parent)
        hook.writeText("#!/bin/sh\ntouch \"${folder.resolve("hook-ran").toString().replace('\\', '/')}\"\n")
        hook.toFile().setExecutable(true)
        git(repository, "config", "core.splitIndex", "true")
        val before = contentOf(repository, first, second)

        assertEquals(MergeForecast.Conflict, forecasts(first, second)["app.txt"])

        assertEquals(before, contentOf(repository, first, second))
        assertFalse(Files.exists(folder.resolve("hook-ran")))
        assertEquals(1, temporaryFolders.size)
    }

    @Test
    fun `a file touched in both worktrees without changing it isn't shared and leaves the index as it was`() {
        val first = worktree("first")
        val second = worktree("second")
        write(first, "new.txt", "first")
        write(second, "new.txt", "second")
        val index = Path.of(git(first, "rev-parse", "--path-format=absolute", "--git-path", "index").trim())
        val old = FileTime.from(Instant.parse("2026-01-01T00:00:00Z"))
        listOf(first, second).forEach { Files.setLastModifiedTime(it.resolve("app.txt"), old) }
        Files.setLastModifiedTime(index, old)
        val before = index.readBytes().toList()

        assertEquals(setOf("new.txt"), forecasts(first, second).keys)

        assertEquals(old, Files.getLastModifiedTime(index))
        assertEquals(before, index.readBytes().toList())
    }

    @Test
    fun `binary files and mode changes count as changed`() {
        val worktrees = listOf(worktree("first"), worktree("second"))
        repository.resolve("image.bin").writeBytes(byteArrayOf(0, 1))
        commit(repository, "more files")
        worktrees.forEach { worktree ->
            git(worktree, "merge", "--quiet", "develop")
            worktree.resolve("image.bin").writeBytes(byteArrayOf(0, 2))
            git(worktree, "update-index", "--chmod=+x", "app.txt")
            worktree.resolve("app.txt").toFile().setExecutable(true)
        }

        assertEquals(setOf("app.txt", "image.bin"), forecasts(*worktrees.toTypedArray()).keys)
    }

    @Test
    fun `names with tabs count as changed`() {
        assumeFalse("Windows doesn't allow tabs in file names", isWindowsHost)
        val worktrees = listOf(worktree("first"), worktree("second"))
        write(repository, "tab\tname.txt", "base")
        commit(repository, "more files")
        worktrees.forEach { worktree ->
            git(worktree, "merge", "--quiet", "develop")
            write(worktree, "tab\tname.txt", "changed")
        }

        assertEquals(setOf("tab\tname.txt"), forecasts(*worktrees.toTypedArray()).keys)
    }
}
