package dev.taxilane.cli

import dev.taxilane.domain.FakeAndroidSdk
import dev.taxilane.domain.FakeAppleSimulators
import dev.taxilane.domain.FakeDerivedDataSource
import dev.taxilane.domain.FakeEnvironmentStateStore
import dev.taxilane.domain.FakeGradleDaemonSource
import dev.taxilane.domain.FakeHerdrConfigSource
import dev.taxilane.domain.FakeKmpTestWiring
import dev.taxilane.domain.FakeMachineCapacity
import dev.taxilane.domain.FakePortProbe
import dev.taxilane.domain.FakeProjectRepository
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeResourceLimitsRepository
import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.ScriptedShellCommandExecutor
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.model.CapacityProfile
import dev.taxilane.domain.model.ResourceSettings
import dev.taxilane.domain.usecase.AgentInstructionsBlock
import dev.taxilane.engine.fakeEngine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AgentFileLinksCommandsTest {

    private val home = "/home/dev"
    private val base = "$home/projects/main-repo"
    private val linked = "$home/projects/worktrees/TASK-123"
    private val dotfiles = "$home/dotfiles"
    private val userSettings = "$home/.claude/settings.json"
    private val out = StringBuilder()
    private val err = StringBuilder()
    private val files = InMemoryFileManager().apply {
        createDirectory("$base/.git")
        writeText("$linked/.git", "gitdir: $base/.git/worktrees/TASK-123\n")
    }

    private val executor = object : ScriptedShellCommandExecutor() {
        override suspend fun respond(command: List<String>, workingDirectory: String?): CommandResult {
            val topLevel = listOf(linked, base).firstOrNull { workingDirectory?.startsWith(it) == true }.orEmpty()
            return CommandResult(command, if (topLevel.isEmpty()) 128 else 0, if ("--show-toplevel" in command) "$topLevel\n" else "", "")
        }
    }

    private fun run(vararg arguments: String, workingDirectory: String = base, answer: String? = null): Int {
        out.clear()
        err.clear()
        return TaxilaneCli(
            engine = fakeEngine(
                cliEnginePorts(
                    executor = executor,
                    fileManager = files,
                    projectRepository = FakeProjectRepository(emptyList()),
                    provisioningSource = FakeRepositoryProvisioningSource(),
                    gradleDaemons = FakeGradleDaemonSource(),
                    gradleUserHome = "$home/.gradle",
                    environmentStateStore = FakeEnvironmentStateStore(),
                    portProbe = FakePortProbe(),
                    androidSdk = FakeAndroidSdk(),
                    appleSimulators = FakeAppleSimulators(),
                    kmpTestWiring = FakeKmpTestWiring(),
                    resourceLimits = FakeResourceLimitsRepository(ResourceSettings(CapacityProfile.PER_WORKTREE)),
                    machineCapacity = FakeMachineCapacity(),
                    derivedData = FakeDerivedDataSource(),
                    herdrConfig = FakeHerdrConfigSource(),
                    workingDirectory = workingDirectory,
                    environment = hostEnvironment(home, emptyMap()),
                ),
            ),
            workingDirectory = workingDirectory,
            out = out,
            err = err,
            canonicalPath = { it.trimEnd('/') },
            environment = hostEnvironment(home, emptyMap()),
            readAnswer = { answer },
        ).run(arguments.toList())
    }

    @Test
    fun `hooks name both ends of the link before asking and write the far one`() {
        files.writeText("$dotfiles/settings.json", "{}")
        files.createSymbolicLink("$dotfiles/settings.json", userSettings)

        assertEquals(0, run("hooks", "install", answer = "y"), err.toString())

        assertTrue("Changes to $userSettings (a link to $dotfiles/settings.json):" in out.lines(), out.toString())
        assertTrue("taxilane hook" in files.readText("$dotfiles/settings.json").orEmpty())
        assertTrue(files.isSymbolicLink(userSettings))
        assertEquals(0, run("hooks", "uninstall", "--yes"), err.toString())
        assertFalse("taxilane" in files.readText("$dotfiles/settings.json").orEmpty())
    }

    @Test
    fun `hooks that can't be written fail without asking`() {
        files.writeText("$dotfiles/settings.json", "{}")
        files.createSymbolicLink("$dotfiles/settings.json", userSettings)
        files.readOnly += "$dotfiles/settings.json"

        assertEquals(1, run("hooks", "install", answer = "y"))

        assertTrue("$dotfiles/settings.json can't be written" in err, err.toString())
        assertFalse("[y/N]" in err, err.toString())
    }

    @Test
    fun `project hooks don't follow a link outside the repository`() {
        files.writeText("$dotfiles/settings.json", "{}")
        files.createSymbolicLink("$dotfiles/settings.json", "$base/.claude/settings.json")

        assertEquals(1, run("hooks", "install", "--project", "--yes"))

        assertTrue("$dotfiles/settings.json" in err, err.toString())
        assertEquals("{}", files.readText("$dotfiles/settings.json"))
    }

    @Test
    fun `the guide block follows a user's link and names it`() {
        files.writeText("$dotfiles/AGENTS.md", "# Mine\n")
        files.createSymbolicLink("$dotfiles/AGENTS.md", "$home/.codex/AGENTS.md")

        assertEquals(0, run("guide", "install", "--agent", "codex", "--yes"), err.toString())

        assertTrue("Will write this block to $home/.codex/AGENTS.md (a link to $dotfiles/AGENTS.md):" in out.lines(), out.toString())
        assertEquals("# Mine\n\n${AgentInstructionsBlock.current()}\n", files.readText("$dotfiles/AGENTS.md"))
        assertEquals(0, run("guide", "uninstall", "--agent", "codex", "--yes"), err.toString())
        assertEquals("# Mine\n", files.readText("$dotfiles/AGENTS.md"))
    }

    @Test
    fun `a worktree's instructions linked to the main checkout are refused naming them`() {
        files.writeText("$base/AGENTS.md", "# Team\n")
        files.createSymbolicLink("$base/AGENTS.md", "$linked/AGENTS.md")

        assertEquals(1, run("guide", "install", "--project", "--yes", workingDirectory = linked))

        assertTrue("$base/AGENTS.md" in err, err.toString())
        assertEquals("# Team\n", files.readText("$base/AGENTS.md"))
        assertTrue(files.isSymbolicLink("$linked/AGENTS.md"))
    }

    @Test
    fun `a file given by path is held to its repository, also written with dots`() {
        files.writeText("$dotfiles/notes.md", "mine\n")
        files.createSymbolicLink("$dotfiles/notes.md", "$base/docs/AGENTS.md")
        files.createSymbolicLink("$dotfiles/notes.md", "$home/notes.md")

        assertEquals(1, run("guide", "install", "--file", "docs/AGENTS.md", "--yes"))
        assertEquals(1, run("guide", "install", "--file", "$home/projects/../projects/main-repo/docs/AGENTS.md", "--yes"))
        assertEquals("mine\n", files.readText("$dotfiles/notes.md"))

        assertEquals(0, run("guide", "install", "--file", "$home/notes.md", "--yes"), err.toString())
        assertTrue("taxilane:guide" in files.readText("$dotfiles/notes.md").orEmpty())
        assertTrue(files.isSymbolicLink("$home/notes.md"))
    }

    @Test
    fun `uninstall says before asking which files it can't change`() {
        files.writeText("$dotfiles/settings.json", "{}")
        files.createSymbolicLink("$dotfiles/settings.json", userSettings)
        assertEquals(0, run("hooks", "install", "--yes"), err.toString())
        files.readOnly += "$dotfiles/settings.json"

        assertEquals(0, run("uninstall", answer = "n"), err.toString())
        assertTrue("    it can't be removed: $dotfiles/settings.json can't be written" in out, out.toString())

        assertEquals(0, run("uninstall", "--json"), err.toString())
        assertTrue("\"outcome\":\"pending\",\"error\":\"$dotfiles/settings.json can't be written" in out, out.toString())
    }
}
