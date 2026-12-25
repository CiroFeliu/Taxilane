package dev.taxilane.cli

import dev.taxilane.domain.usecase.multirepoMembers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource

class GroupsWatchCommandTest {

    private val fixture = MultirepoStatusFixture()
    private val out = StringBuilder()
    private val task = "${fixture.worktrees}/app/TASK-1"

    private fun watch(checks: Int, onPause: (Int) -> Unit = {}): List<JsonObject> {
        val clock = TestTimeSource()
        var done = 0
        val output = WatchOutput(out) { millis ->
            clock += millis.milliseconds
            done++
            if (done >= checks) throw CancellationException("enough checks")
            onPause(done)
        }
        val engine = fixture.engine()
        runBlocking {
            val multirepo = engine.resolveMultirepo(fixture.folder).getOrThrow()!!.multirepo
            try {
                GroupsWatchCommand(groupsReader(engine), fixture.files, output, clock).run(multirepo, multirepoMembers(multirepo, fixture.projects), 5)
            } catch (_: CancellationException) {
                Unit
            }
        }
        return out.lines().filter { it.isNotBlank() }.map { Json.parseToJsonElement(it).jsonObject }
    }

    private fun gitChanges(repository: String) = fixture.files.writeText("$repository/.git/HEAD", "ref: refs/heads/develop")

    private fun listings() = fixture.git.calls.count { it.first.take(3) == listOf("git", "worktree", "list") }

    private fun JsonObject.appTask(): JsonObject = getValue("groups").jsonArray.single().jsonObject.getValue("repos").jsonArray
        .map { it.jsonObject }.single { it.getValue("alias").jsonPrimitive.content == "app" }

    @Test
    fun `nothing is printed or read again while nothing changes`() {
        assertEquals(1, watch(checks = 3).size)
        assertEquals(2, listings())
    }

    @Test
    fun `a change in one repository prints the groups again on the next check`() {
        val lines = watch(checks = 2) {
            fixture.repositoryNamed(fixture.app).dirty[task] = 2
            gitChanges(fixture.app)
        }

        assertEquals(listOf("0", "2"), lines.map { it.appTask().getValue("uncommittedChanges").jsonPrimitive.content })
    }

    @Test
    fun `an unstaged edit shows after a minute`() {
        val edit = { _: Int -> fixture.repositoryNamed(fixture.app).dirty[task] = 1 }

        assertEquals(1, watch(checks = 12, edit).size)
        out.clear()
        fixture.repositoryNamed(fixture.app).dirty.clear()
        assertEquals(2, watch(checks = 13, edit).size)
    }

    @Test
    fun `a repository that failed to be listed is read again on the next check`() {
        val (good, failed, recovered) = watch(checks = 3) { done ->
            if (done == 1) gitChanges(fixture.api)
            fixture.repositoryNamed(fixture.api).failList = done == 1
        }

        assertEquals(setOf("api"), failed.getValue("failures").jsonObject.keys)
        assertEquals(good, recovered)
    }

    @Test
    fun `a status that failed to be read is read again on the next check`() {
        val (good, failed, recovered) = watch(checks = 3) { done ->
            if (done == 1) gitChanges(fixture.app)
            fixture.repositoryNamed(fixture.app).unreadableStatus.apply { if (done == 1) add(task) else clear() }
        }

        assertTrue("statusProblem" in failed.appTask(), failed.toString())
        assertEquals(good, recovered)
    }

    @Test
    fun `bases that failed to be read are read again on the next check`() {
        fixture.repositoryNamed(fixture.app).apply {
            remoteBranches += "epic/x"
            recordedBases["feature/TASK-1"] = "epic/x"
        }
        listOf("--get-regexp", "refs/remotes/origin/epic/x").forEach { failing ->
            out.clear()
            val lines = watch(checks = 3) { done ->
                if (done == 1) gitChanges(fixture.app)
                fixture.git.timesOut = { command, _ -> done == 1 && failing in command }
            }

            assertEquals(listOf("epic/x", "develop", "epic/x"), lines.map { it.appTask().getValue("base").jsonPrimitive.content }, failing)
        }
    }

    @Test
    fun `a repository whose Git metadata can't be watched is read on every check`() {
        fixture.files.deleteRecursively("${fixture.api}/.git")
        fixture.files.writeText("${fixture.api}/.git", "gitdir: /elsewhere/product-api.git")

        watch(checks = 2)

        assertEquals(4, listings())
    }

    @Test
    fun `an agent shows without a Git change and stays while the process scan fails`() {
        val lines = watch(checks = 4) { done ->
            fixture.git.ps = if (done >= 1) "4242 /home/dev/.local/bin/claude\n" else ""
            fixture.git.lsof = if (done >= 1) "p4242\ncclaude\nfcwd\nn$task\n" else ""
            fixture.git.failsPs = done == 2
        }

        assertEquals(listOf(0, 1), lines.map { it.appTask().getValue("agents").jsonArray.size })
    }
}
