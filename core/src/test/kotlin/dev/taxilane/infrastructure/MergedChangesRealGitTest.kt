package dev.taxilane.infrastructure

import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.usecase.holdsChangesOf
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeFalse
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class MergedChangesRealGitTest {

    private val folder: Path = createTempDirectory("merged-changes").toRealPath()
    private val repository: Path = folder.resolve("repo")
    private val executor = ProcessBuilderShellCommandExecutor(path = null)
    private val environment = mapOf(
        "GIT_CONFIG_GLOBAL" to Files.createFile(folder.resolve("empty-gitconfig")).toString(),
        "GIT_CONFIG_NOSYSTEM" to "1",
        "GIT_AUTHOR_NAME" to "Test",
        "GIT_AUTHOR_EMAIL" to "test@example.com",
        "GIT_COMMITTER_NAME" to "Test",
        "GIT_COMMITTER_EMAIL" to "test@example.com",
    )

    init {
        Files.createDirectories(repository)
        git("init", "--quiet", "--initial-branch", "develop")
        write("app.txt", (1..10).joinToString("\n") { "line $it" })
        commit("initial")
    }

    @AfterTest
    fun deleteFolder() {
        NioFileManager().deleteRecursively(folder.toString())
    }

    private fun git(vararg args: String): String {
        val result = runBlocking { executor.executeWithin(listOf("git", *args), 30.seconds, repository.toString(), environment) }
        assertTrue(result.isSuccess, "git ${args.joinToString(" ")}: ${result.stderr}")
        return result.stdout
    }

    private fun write(file: String, content: String) {
        repository.resolve(file).writeText("$content\n")
    }

    private fun commit(message: String) {
        git("add", "--all")
        git("commit", "--quiet", "--allow-empty", "-m", message)
    }

    private fun editLine(line: Int, text: String) {
        write("app.txt", (1..10).joinToString("\n") { if (it == line) text else currentLine(it) })
    }

    private fun currentLine(line: Int): String = Files.readAllLines(repository.resolve("app.txt"))[line - 1]

    private fun branchWithLineEdit(branch: String, line: Int, text: String) {
        git("switch", "--quiet", "-c", branch, "develop")
        editLine(line, "$text draft")
        commit("$branch draft")
        editLine(line, text)
        commit("$branch final")
        git("switch", "--quiet", "develop")
    }

    private fun onBranch(branch: String, changes: () -> Unit) {
        val exists = runBlocking {
            executor.executeWithin(listOf("git", "rev-parse", "--verify", "--quiet", "refs/heads/$branch"), 30.seconds, repository.toString(), environment)
        }.isSuccess
        if (exists) git("switch", "--quiet", branch) else git("switch", "--quiet", "-c", branch, "develop")
        changes()
        git("switch", "--quiet", "develop")
    }

    private fun removeLineThatDevelopEdits(branch: String) {
        git("switch", "--quiet", "-c", branch, "develop")
        write("app.txt", (1..10).filter { it != 2 }.joinToString("\n") { "line $it" })
        commit("remove line 2")
        git("switch", "--quiet", "develop")
        editLine(2, "edited in develop")
        commit("edit line 2")
    }

    private fun developCommit(file: String) {
        write(file, file)
        commit("develop $file")
    }

    private fun squashInto(branch: String) {
        git("merge", "--squash", "--quiet", branch)
        commit("squash $branch")
    }

    private fun localAttributes(content: String) {
        val attributes = repository.resolve(".git/info/attributes")
        Files.createDirectories(attributes.parent)
        attributes.writeText("$content\n")
    }

    private fun alwaysSucceedingDriver(name: String) {
        git("config", "merge.$name.driver", "true")
    }

    private fun mergeEachOtherResolving(branch: String, branchLine: String, developLine: String) {
        val developTip = git("rev-parse", "develop").trim()
        git("merge", "--quiet", "--no-commit", "--strategy=ours", branch)
        editLine(2, developLine)
        commit("merge $branch")
        git("switch", "--quiet", branch)
        git("merge", "--quiet", "--no-commit", "--strategy=ours", developTip)
        editLine(2, branchLine)
        commit("merge develop")
        git("switch", "--quiet", "develop")
    }

    private fun holds(branch: String) = runBlocking { holdsChangesOf(executor, repository.toString(), branch, "develop") }

    @Test
    fun `a squash merge followed by more commits holds the branch's changes`() {
        branchWithLineEdit("feature", 2, "feature")
        developCommit("other.txt")
        squashInto("feature")
        developCommit("later.txt")

        assertTrue(holds("feature"))
    }

    @Test
    fun `a rebase merge holds the branch's changes`() {
        branchWithLineEdit("feature", 2, "feature")
        developCommit("other.txt")
        git("switch", "--quiet", "-c", "replayed", "feature")
        git("rebase", "--quiet", "develop")
        git("switch", "--quiet", "develop")
        git("merge", "--ff-only", "--quiet", "replayed")
        developCommit("later.txt")

        assertTrue(holds("feature"))
    }

    @Test
    fun `a squash of two branches together holds each branch's changes`() {
        branchWithLineEdit("first", 2, "first")
        branchWithLineEdit("second", 8, "second")
        git("switch", "--quiet", "-c", "together", "first")
        git("merge", "--quiet", "--no-edit", "second")
        git("switch", "--quiet", "develop")
        developCommit("other.txt")
        squashInto("together")

        assertTrue(holds("first"))
        assertTrue(holds("second"))
    }

    @Test
    fun `a branch whose changes the target lacks isn't held`() {
        branchWithLineEdit("feature", 2, "feature")
        developCommit("other.txt")

        assertFalse(holds("feature"))
    }

    @Test
    fun `commits that cancel out aren't held`() {
        git("switch", "--quiet", "-c", "feature", "develop")
        write("scratch.txt", "scratch")
        commit("add scratch")
        Files.delete(repository.resolve("scratch.txt"))
        commit("remove scratch")
        git("switch", "--quiet", "develop")
        developCommit("other.txt")

        assertFalse(holds("feature"))
    }

    @Test
    fun `a merge driver that folds the branch's change away doesn't make it held`() {
        write(".gitattributes", "app.txt merge=union")
        commit("union merges")
        removeLineThatDevelopEdits("feature")

        assertFalse(holds("feature"))
    }

    @Test
    fun `a default merge driver that folds the branch's change away doesn't make it held`() {
        git("config", "merge.default", "union")
        removeLineThatDevelopEdits("feature")

        assertFalse(holds("feature"))
    }

    @Test
    fun `a configured driver named like the built-in text merge doesn't make a branch held`() {
        git("config", "merge.text.driver", "true")
        removeLineThatDevelopEdits("feature")

        assertFalse(holds("feature"))
    }

    @Test
    fun `a union merge in the local attributes file doesn't make a branch held`() {
        localAttributes("app.txt merge=union")
        removeLineThatDevelopEdits("feature")

        assertFalse(holds("feature"))
    }

    @Test
    fun `a configured driver in the local attributes file doesn't make a branch held, from any worktree`() {
        alwaysSucceedingDriver("Keep.Ours")
        localAttributes("app.txt merge=Keep.Ours")
        removeLineThatDevelopEdits("feature")
        val worktree = folder.resolve("worktree").toString()
        git("worktree", "add", "--quiet", worktree, "feature")

        assertFalse(holds("feature"))
        assertFalse(runBlocking { holdsChangesOf(executor, worktree, "HEAD", "develop") })
    }

    @Test
    fun `a binary merge in the local attributes file doesn't make a branch with several fork points held`() {
        branchWithLineEdit("feature", 2, "feature")
        editLine(2, "develop")
        commit("edit line 2")
        mergeEachOtherResolving("feature", branchLine = "line 2", developLine = "resolved in develop")
        localAttributes("app.txt merge=binary")

        assertFalse(holds("feature"))
    }

    @Test
    fun `a binary file with a driver in the local attributes file doesn't make a branch with several fork points held`() {
        write("image.bin", "original\u0000")
        commit("add image")
        git("switch", "--quiet", "-c", "feature")
        write("image.bin", "feature\u0000")
        commit("feature image")
        git("switch", "--quiet", "develop")
        write("image.bin", "develop\u0000")
        commit("develop image")
        val developTip = git("rev-parse", "develop").trim()
        git("merge", "--quiet", "--no-commit", "--strategy=ours", "feature")
        write("image.bin", "resolved\u0000")
        commit("merge feature")
        git("switch", "--quiet", "feature")
        git("merge", "--quiet", "--strategy=ours", "--no-edit", developTip)
        git("switch", "--quiet", "develop")

        listOf("union", "binary").forEach { driver ->
            localAttributes("image.bin merge=$driver")
            assertFalse(holds("feature"), driver)
        }
    }

    @Test
    fun `the merge leaves its temporary files out of the working tree`() {
        val directories = mutableListOf<String?>()
        val recorder = object : ShellCommandExecutor by executor {
            override suspend fun executeWithin(
                command: List<String>,
                timeout: Duration,
                workingDirectory: String?,
                environment: Map<String, String>,
            ): CommandResult {
                if ("merge-tree" in command) directories += workingDirectory
                return executor.executeWithin(command, timeout, workingDirectory, environment)
            }
        }
        localAttributes("app.txt merge=union")
        removeLineThatDevelopEdits("feature")

        assertFalse(runBlocking { holdsChangesOf(recorder, repository.toString(), "feature", "develop") })
        assertEquals(listOf(repository.resolve(".git")), directories.map { Path.of(it.orEmpty()) })
    }

    @Test
    fun `a squash merge of a file with a driver in the local attributes file holds the branch's changes`() {
        alwaysSucceedingDriver("keep")
        branchWithLineEdit("feature", 2, "feature")
        squashInto("feature")
        editLine(8, "later")
        commit("edit line 8")

        listOf("union", "keep", "undefined").forEach { driver ->
            localAttributes("app.txt merge=$driver")
            assertTrue(holds("feature"), driver)
        }
    }

    @Test
    fun `a squash merge whose lines the target edited again isn't held`() {
        branchWithLineEdit("feature", 2, "feature")
        squashInto("feature")
        editLine(2, "edited again")
        commit("edit again")

        assertFalse(holds("feature"))
    }

    @Test
    fun `a squash-merged branch that then undoes part of its change isn't merged`() {
        write("notes.txt", "notes")
        commit("add notes")
        onBranch("feature") {
            editLine(2, "feature")
            write("notes.txt", "feature notes")
            commit("feature")
        }
        squashInto("feature")
        developCommit("later.txt")
        onBranch("feature") {
            write("notes.txt", "notes")
            commit("undo notes")
        }

        assertFalse(holds("feature"))
    }

    @Test
    fun `a squash-merged branch that then undoes some lines of a file isn't merged`() {
        onBranch("feature") {
            editLine(2, "feature")
            editLine(8, "feature too")
            commit("feature")
        }
        squashInto("feature")
        developCommit("later.txt")
        onBranch("feature") {
            editLine(8, "line 8")
            commit("undo line 8")
        }

        assertFalse(holds("feature"))
    }

    @Test
    fun `a squash-merged branch that then undoes its change to a file named with a space isn't merged`() {
        assumeFalse("Windows doesn't allow a file named with a space", isWindowsHost)
        write(" ", "blank")
        commit("add a file named with a space")
        onBranch("feature") {
            editLine(2, "feature")
            write(" ", "feature")
            commit("feature")
        }
        squashInto("feature")
        onBranch("feature") {
            write(" ", "blank")
            commit("undo the file named with a space")
        }

        assertFalse(holds("feature"))
    }

    @Test
    fun `a squash-merged branch that then undoes its change to a submodule ignored in diffs isn't merged`() {
        fun submoduleAt(commit: Char) = git("update-index", "--add", "--cacheinfo", "160000,${commit.toString().repeat(40)},sub")
        Files.createDirectories(repository.resolve("sub"))
        write(".gitmodules", "[submodule \"sub\"]\n\tpath = sub\n\turl = ./sub\n\tignore = all")
        submoduleAt('a')
        commit("add a submodule")
        onBranch("feature") {
            editLine(2, "feature")
            submoduleAt('b')
            commit("feature")
        }
        squashInto("feature")
        developCommit("later.txt")
        onBranch("feature") {
            submoduleAt('a')
            commit("undo the submodule")
        }

        assertFalse(holds("feature"))
    }

    @Test
    fun `a squash merge of a branch with drafts holds its changes after the target changes the same file`() {
        branchWithLineEdit("feature", 2, "feature")
        squashInto("feature")
        editLine(8, "later")
        commit("edit line 8")

        assertTrue(holds("feature"))
    }

    @Test
    fun `a squash merge of a branch that merged its target holds its changes after the target changes the same lines again`() {
        onBranch("feature") {
            editLine(2, "feature")
            commit("feature")
        }
        editLine(8, "develop")
        commit("edit line 8")
        onBranch("feature") { git("merge", "--quiet", "--no-edit", "develop") }
        squashInto("feature")
        editLine(8, "develop again")
        commit("edit line 8 again")

        assertTrue(holds("feature"))
    }

    @Test
    fun `a squash-merged branch that put back lines the target then changed isn't merged`() {
        onBranch("feature") {
            editLine(5, "scratch")
            commit("scratch")
            editLine(5, "line 5")
            editLine(2, "feature")
            commit("feature")
        }
        squashInto("feature")
        editLine(5, "develop")
        commit("edit line 5")

        assertFalse(holds("feature"))
    }
}
