package dev.taxilane.cli

import dev.taxilane.domain.FakeAndroidSdk
import dev.taxilane.domain.FakeAppleSimulators
import dev.taxilane.domain.FakeDerivedDataSource
import dev.taxilane.domain.FakeEnvironmentStateStore
import dev.taxilane.domain.FakeGitHubClient
import dev.taxilane.domain.FakeGradleDaemonSource
import dev.taxilane.domain.FakeHerdrConfigSource
import dev.taxilane.domain.FakeKmpTestWiring
import dev.taxilane.domain.FakeMachineCapacity
import dev.taxilane.domain.FakeMultirepoSource
import dev.taxilane.domain.FakeOrcaClient
import dev.taxilane.domain.FakePortProbe
import dev.taxilane.domain.FakeProjectRepository
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeResourceLimitsRepository
import dev.taxilane.domain.ScriptedShellCommandExecutor
import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.model.MergedPullRequest
import dev.taxilane.domain.model.MultirepoDeclaration
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.ResourceSettings
import dev.taxilane.engine.fakeEngine
import dev.taxilane.infrastructure.NioFileManager
import dev.taxilane.infrastructure.ProcessBuilderShellCommandExecutor
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.io.path.exists
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class CleanMergedPullRequestsTest {

    private val folder: Path = createTempDirectory("clean-pull-requests").toRealPath()
    private val product: Path = folder.resolve("product")
    private val repository: Path = product.resolve("product-app")
    private val worktree: Path = folder.resolve("worktrees/app/TASK-1")
    private val processes = ProcessBuilderShellCommandExecutor(path = null)
    private val environment = mapOf(
        "GIT_CONFIG_GLOBAL" to Files.createFile(folder.resolve("empty-gitconfig")).toString(),
        "GIT_CONFIG_NOSYSTEM" to "1",
        "GIT_AUTHOR_NAME" to "Test",
        "GIT_AUTHOR_EMAIL" to "test@example.com",
        "GIT_COMMITTER_NAME" to "Test",
        "GIT_COMMITTER_EMAIL" to "test@example.com",
    )
    private val onlyGit = object : ScriptedShellCommandExecutor() {
        override suspend fun respond(command: List<String>, workingDirectory: String?): CommandResult {
            if (timesOut(command)) throw CommandExecutionException.TimedOut(command, 30.seconds)
            return if (command.first() == "git") processes.executeWithin(command, 30.seconds, workingDirectory, environment) else CommandResult(command, 0, "", "")
        }
    }
    private var timesOut: (List<String>) -> Boolean = { false }
    private val gitHub = FakeGitHubClient()
    private val out = StringBuilder()
    private val err = StringBuilder()

    init {
        Files.createDirectories(repository)
        git("init", "--quiet", "--initial-branch", "develop")
        commit("initial")
        git("worktree", "add", "--quiet", "-b", "feature/TASK-1", worktree.toString())
        commit("feature", worktree)
        git("config", "branch.feature/TASK-1.remote", "origin")
        git("config", "branch.feature/TASK-1.merge", "refs/heads/feature/TASK-1")
        val merge = commit("feature")
        commit("edited again")
        val pullRequest = MergedPullRequest(setOf(git("rev-parse", "feature/TASK-1")), merge)
        gitHub.merged = { listOf(pullRequest) }
    }

    @AfterTest
    fun deleteFolder() {
        NioFileManager().deleteRecursively(folder.toString())
    }

    private fun git(vararg args: String, directory: Path = repository): String {
        val result = runBlocking { processes.executeWithin(listOf("git", *args), 30.seconds, directory.toString(), environment) }
        assertTrue(result.isSuccess, "git ${args.joinToString(" ")}: ${result.stderr}")
        return result.stdout.trim()
    }

    private fun commit(content: String, directory: Path = repository): String {
        directory.resolve("app.txt").writeText("$content\n")
        git("add", "--all", directory = directory)
        git("commit", "--quiet", "-m", "$content in ${directory.fileName}", directory = directory)
        return git("rev-parse", "HEAD", directory = directory)
    }

    private fun run(vararg args: String, from: Path = repository): Int {
        val config = ProjectConfig(repository.toString(), worktree.parent.toString(), emptyList(), mainBranch = "develop")
        val declaration = MultirepoDeclaration(linkedMapOf("app" to "product-app"), worktreesRoot = "../worktrees", defaultRepos = listOf("app"))
        val ports = cliEnginePorts(
            executor = onlyGit,
            fileManager = NioFileManager(),
            projectRepository = FakeProjectRepository(listOf(Project("app", "product-app", config))),
            provisioningSource = FakeRepositoryProvisioningSource(),
            gradleDaemons = FakeGradleDaemonSource(),
            gradleUserHome = folder.resolve("gradle").toString(),
            environmentStateStore = FakeEnvironmentStateStore(),
            portProbe = FakePortProbe(),
            androidSdk = FakeAndroidSdk(),
            appleSimulators = FakeAppleSimulators(),
            kmpTestWiring = FakeKmpTestWiring(),
            resourceLimits = FakeResourceLimitsRepository(ResourceSettings()),
            machineCapacity = FakeMachineCapacity(),
            derivedData = FakeDerivedDataSource(),
            herdrConfig = FakeHerdrConfigSource(),
            orca = FakeOrcaClient(installed = false),
            gitHub = gitHub,
            multirepos = FakeMultirepoSource(mapOf(product.invariantSeparatorsPathString to declaration)),
            environment = hostEnvironment(folder.toString()),
        )
        out.clear()
        return TaxilaneCli(
            engine = fakeEngine(ports),
            workingDirectory = from.toString(),
            out = out,
            err = err,
            environment = hostEnvironment(folder.toString()),
        ).run(args.toList())
    }

    private fun branches(): String = git("branch", "--format=%(refname:short)")

    @Test
    fun `clean lists a merged pull request nobody recorded and status agrees afterwards`() {
        run("status")
        assertFalse(out.contains("merged"), out.toString())
        assertTrue(gitHub.mergedLookups.isEmpty())

        assertEquals(0, run("clean"), err.toString())
        assertTrue(out.lines().contains("would remove ${worktree.invariantSeparatorsPathString}"), out.toString())

        run("status")
        assertTrue(out.contains("merged"), out.toString())
        assertEquals(1, gitHub.mergedLookups.size)
    }

    @Test
    fun `clean removes the worktree and its branch`() {
        assertEquals(0, run("clean", "--yes", "--delete-branches"), err.toString())

        assertFalse(worktree.exists())
        assertEquals("develop", branches())
    }

    @Test
    fun `clean keeps a branch with work made after the merge`() {
        run("clean")
        commit("work after the merge", worktree)

        assertEquals(0, run("clean", "--yes", "--delete-branches"), err.toString())
        assertEquals("Nothing to clean up.\n", out.toString())
        assertTrue(worktree.exists())
    }

    @Test
    fun `clean says the same as before when GitHub can't be asked`() {
        gitHub.merged = { null }

        assertEquals(0, run("clean"))
        assertEquals("Nothing to clean up.\n", out.toString())
        assertEquals("", err.toString())
    }

    @Test
    fun `clean keeps going when Git runs out of time during the lookup`() {
        timesOut = { "refs/heads/feature/TASK-1^{commit}" in it }

        assertEquals(0, run("clean"), err.toString())
        assertEquals("Nothing to clean up.\n", out.toString())
    }

    @Test
    fun `clean asks nothing about a worktree whose status can't be read or whose folder is gone`() {
        val index = Path.of(git("rev-parse", "--absolute-git-dir", directory = worktree), "index")
        index.writeText("not an index")
        assertEquals(0, run("clean"), err.toString())
        assertTrue(out.startsWith("skipped ${worktree.invariantSeparatorsPathString}"), out.toString())

        NioFileManager().deleteRecursively(worktree.toString())
        assertEquals(0, run("clean", from = product), err.toString())
        assertTrue(out.contains("would remove"), out.toString())
        assertTrue(gitHub.mergedLookups.isEmpty())
    }

    @Test
    fun `clean of a multirepo folder lists the group and removes it`() {
        assertEquals(0, run("clean", from = product), err.toString())
        assertTrue(out.contains("would remove") && out.contains(worktree.invariantSeparatorsPathString), out.toString())

        assertEquals(0, run("clean", "--yes", "--delete-branches", from = product), err.toString())
        assertFalse(worktree.exists())
        assertEquals("develop", branches())
    }
}
