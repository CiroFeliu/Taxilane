package dev.taxilane.architecture

import dev.taxilane.infrastructure.NioFileManager
import dev.taxilane.infrastructure.ProcessBuilderShellCommandExecutor
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class RatchetBaseTest {

    private val folder: Path = createTempDirectory("ratchet-base").toRealPath()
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
        SourceTree.MODULES.forEach { repository.resolve(it).createDirectories() }
        git("init", "--quiet", "--initial-branch", "develop")
        writeCap(99)
        writeBaseline("LongMethod:A.kt:A", "LongMethod:B.kt:B")
        commit("initial")
        git("switch", "--quiet", "-c", "feature")
        commit("feature")
    }

    @AfterTest
    fun deleteFolder() {
        NioFileManager().deleteRecursively(folder.toString())
    }

    private fun git(vararg args: String, directory: Path = repository): String {
        val result = runBlocking { executor.executeWithin(listOf("git", *args), 30.seconds, directory.toString(), environment) }
        assertTrue(result.isSuccess, "git ${args.joinToString(" ")}: ${result.stderr}")
        return result.stdout
    }

    private fun write(path: String, content: String) {
        val file = repository.resolve(path)
        file.parent.createDirectories()
        file.writeText(content)
    }

    private fun writeCap(cap: Int) = write(RatchetBase.EXCEPTIONS_PATH, "const val LEGACY_FILE_MANAGER_FAKE_USERS = $cap\n")

    private fun writeBaseline(vararg ids: String) = write(BASELINE, ids.joinToString("") { "<ID>$it</ID>\n" })

    private fun commit(message: String) {
        git("add", "--all")
        git("commit", "--quiet", "--allow-empty", "-m", message)
    }

    private fun commitOn(branch: String, change: () -> Unit) {
        git("switch", "--quiet", branch)
        change()
        commit("change on $branch")
        git("switch", "--quiet", "feature")
    }

    private fun mergeKeepingOwnFiles(branch: String) {
        git("merge", "--quiet", "--strategy", "ours", "-m", "merge $branch", branch)
    }

    private fun loosened(ref: String = "develop") = RatchetBase(repository, ref).loosened()

    @Test
    fun `a cap the base lowered after the branch started is not reported`() {
        commitOn("develop") { writeCap(97) }
        assertEquals(emptyList(), loosened())
    }

    @Test
    fun `a baseline entry the base removed after the branch started is not reported`() {
        commitOn("develop") { writeBaseline("LongMethod:A.kt:A") }
        assertEquals(emptyList(), loosened())
    }

    @Test
    fun `a cap and a baseline entry the branch loosens are reported even when the base moved`() {
        commitOn("develop") { writeCap(97) }
        writeCap(100)
        writeBaseline("LongMethod:A.kt:A", "LongMethod:B.kt:B", "LongMethod:C.kt:C")
        assertEquals(
            listOf(
                "LEGACY_FILE_MANAGER_FAKE_USERS: raised from 99 to 100; exception counts never grow",
                "$BASELINE: new baseline entry LongMethod:C.kt:C; baselines are never regenerated to add findings",
            ),
            loosened(),
        )
    }

    @Test
    fun `merging the base and keeping the old cap is reported`() {
        commitOn("develop") { writeCap(97) }
        mergeKeepingOwnFiles("develop")
        assertEquals(listOf(RAISED_FROM_97), loosened())
    }

    @Test
    fun `keeping the old cap in a merge not committed yet is reported`() {
        commitOn("develop") { writeCap(97) }
        git("merge", "--quiet", "--no-commit", "--no-ff", "develop")
        writeCap(99)
        assertEquals(listOf(RAISED_FROM_97), loosened())
    }

    @Test
    fun `a cap looser than in only one of several merge bases is reported`() {
        git("branch", "epic")
        commitOn("develop") { writeCap(97) }
        git("switch", "--quiet", "epic")
        git("merge", "--quiet", "-m", "merge develop", "develop")
        git("switch", "--quiet", "feature")
        mergeKeepingOwnFiles("develop")
        assertEquals(2, git("merge-base", "--all", "epic", "HEAD").trim().lines().size)
        assertEquals(listOf(RAISED_FROM_97), loosened("epic"))
    }

    @Test
    fun `a base that does not exist fails naming it`() {
        val failure = assertFailsWith<IllegalStateException> { loosened("origin/missing") }
        assertContains(failure.message.orEmpty(), "origin/missing")
        assertContains(failure.message.orEmpty(), "not a known commit")
    }

    @Test
    fun `a base with an unrelated history fails saying there is no merge base`() {
        git("switch", "--quiet", "--orphan", "unrelated")
        commit("unrelated")
        git("switch", "--quiet", "feature")
        val failure = assertFailsWith<IllegalStateException> { loosened("unrelated") }
        assertContains(failure.message.orEmpty(), "HEAD and unrelated have no merge-base")
    }

    @Test
    fun `a shallow clone fails asking for the full history`() {
        val shallow = folder.resolve("shallow")
        git("clone", "--quiet", "--depth", "1", "--no-single-branch", repository.toUri().toString(), shallow.toString(), directory = folder)
        val failure = assertFailsWith<IllegalStateException> { RatchetBase(shallow, "origin/develop").loosened() }
        assertContains(failure.message.orEmpty(), "origin/develop")
        assertContains(failure.message.orEmpty(), "full history")
    }

    private companion object {
        const val BASELINE = "core/detekt-baseline-main.xml"
        const val RAISED_FROM_97 = "LEGACY_FILE_MANAGER_FAKE_USERS: raised from 97 to 99; exception counts never grow"
    }
}
