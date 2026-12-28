package dev.taxilane.domain.usecase

import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.model.AgentFile
import dev.taxilane.domain.model.AgentFileFailure
import dev.taxilane.domain.model.AgentFileProblem
import dev.taxilane.domain.model.HooksInstallState
import dev.taxilane.domain.model.RepositoryFile
import dev.taxilane.domain.model.UserFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AgentFileLinksTest {

    private val repository = "/home/dev/projects/main-repo"
    private val dotfiles = "/home/dev/dotfiles"
    private val userSettings = "/home/dev/.claude/settings.json"
    private val userInstructions = "/home/dev/.codex/AGENTS.md"
    private val files = InMemoryFileManager().apply { createDirectory("$repository/.git") }
    private val hooks = ClaudeCodeHooks(files)
    private val block = AgentInstructionsBlock(files)

    private val projectSettings = ClaudeCodeHooks.projectSettings(repository)
    private val projectInstructions = RepositoryFile("$repository/AGENTS.md", repository)

    private fun hooksProblem(file: AgentFile): AgentFileProblem {
        val previewed = assertFailsWith<AgentFileFailure> { hooks.previewInstall(file).getOrThrow() }.problem
        assertEquals(previewed, assertFailsWith<AgentFileFailure> { hooks.install(file).getOrThrow() }.problem)
        return previewed
    }

    private fun blockProblem(file: AgentFile): AgentFileProblem {
        val prepared = assertFailsWith<AgentFileFailure> { block.prepareChange(file).getOrThrow() }.problem
        assertEquals(prepared, assertFailsWith<AgentFileFailure> { block.install(file).getOrThrow() }.problem)
        return prepared
    }

    @Test
    fun `the hooks go to the end of the user's link and come back out of it`() {
        files.writeText("$dotfiles/settings.json", """{"theme":"dark"}""")
        files.createSymbolicLink("$dotfiles/settings.json", userSettings)

        assertEquals("$dotfiles/settings.json", hooks.previewInstall(UserFile(userSettings)).getOrThrow().linkTarget)
        hooks.install(UserFile(userSettings)).getOrThrow()

        assertTrue(files.isSymbolicLinkTo(userSettings, "$dotfiles/settings.json"))
        assertEquals(HooksInstallState.INSTALLED, hooks.status("$dotfiles/settings.json").getOrThrow().state)

        hooks.uninstall(UserFile(userSettings)).getOrThrow()

        assertTrue(files.isSymbolicLinkTo(userSettings, "$dotfiles/settings.json"))
        assertEquals(HooksInstallState.MISSING, hooks.status("$dotfiles/settings.json").getOrThrow().state)
        assertTrue("dark" in files.readText("$dotfiles/settings.json").orEmpty())
    }

    @Test
    fun `the block goes to the end of the user's chain of links and comes back out of it`() {
        files.writeText("$dotfiles/AGENTS.md", "# Mine\n")
        files.createSymbolicLink("$dotfiles/AGENTS.md", "/home/dev/AGENTS.md")
        files.createSymbolicLink("/home/dev/AGENTS.md", userInstructions)

        assertEquals("$dotfiles/AGENTS.md", block.prepareChange(UserFile(userInstructions)).getOrThrow())
        block.install(UserFile(userInstructions)).getOrThrow()
        assertTrue(block.status("$dotfiles/AGENTS.md").hasBlock)

        block.uninstall(UserFile(userInstructions)).getOrThrow()

        assertEquals("# Mine\n", files.readText("$dotfiles/AGENTS.md"))
        assertTrue(files.isSymbolicLink(userInstructions))
        assertTrue(files.isSymbolicLink("/home/dev/AGENTS.md"))
    }

    @Test
    fun `a linked configuration folder is written at its end`() {
        files.createDirectory("$dotfiles/claude")
        files.createSymbolicLink("$dotfiles/claude", "/home/dev/.claude")

        assertEquals("$dotfiles/claude/settings.json", hooks.previewInstall(UserFile(userSettings)).getOrThrow().linkTarget)
        hooks.install(UserFile(userSettings)).getOrThrow()

        assertTrue(files.isSymbolicLink("/home/dev/.claude"))
        assertTrue(files.exists("$dotfiles/claude/settings.json"))
    }

    @Test
    fun `a repository's link that ends inside it is followed`() {
        files.writeText("$repository/CLAUDE.md", "# Team\n")
        files.createSymbolicLink("CLAUDE.md", projectInstructions.path)

        assertEquals("$repository/CLAUDE.md", block.prepareChange(projectInstructions).getOrThrow())
        block.install(projectInstructions).getOrThrow()

        assertTrue(files.isSymbolicLink(projectInstructions.path))
        assertTrue(block.status("$repository/CLAUDE.md").hasBlock)
    }

    @Test
    fun `a repository's link that leads outside is refused, also through another link`() {
        files.writeText("$dotfiles/secret.md", "secret")
        files.createSymbolicLink("$dotfiles/secret.md", "$repository/docs.md")
        files.createSymbolicLink("docs.md", projectInstructions.path)

        assertEquals(AgentFileProblem.LeadsOutside(projectInstructions.path, "$dotfiles/secret.md", repository), blockProblem(projectInstructions))

        assertEquals("secret", files.readText("$dotfiles/secret.md"))
        assertTrue(files.isSymbolicLink(projectInstructions.path))
    }

    @Test
    fun `a repository's linked folder that leads outside is refused with and without settings in it`() {
        files.createDirectory("$dotfiles/claude")
        files.createSymbolicLink("$dotfiles/claude", "$repository/.claude")
        val problem = AgentFileProblem.LeadsOutside(projectSettings.path, "$dotfiles/claude/settings.json", repository)

        assertEquals(problem, hooksProblem(projectSettings))
        assertFalse(files.exists("$dotfiles/claude/settings.json"))

        files.writeText("$dotfiles/claude/settings.json", "{}")
        assertEquals(problem, hooksProblem(projectSettings))
        assertEquals("{}", files.readText("$dotfiles/claude/settings.json"))
    }

    @Test
    fun `a link into the repository's Git folder is refused`() {
        files.writeText("$repository/.git/config", "[core]\n")
        files.createSymbolicLink(".git/config", projectInstructions.path)

        assertEquals(AgentFileProblem.LeadsOutside(projectInstructions.path, "$repository/.git/config", repository), blockProblem(projectInstructions))
        assertEquals("[core]\n", files.readText("$repository/.git/config"))
    }

    @Test
    fun `a link to the Git file of a linked worktree is refused`() {
        val worktree = "/home/dev/projects/worktrees/TASK-123"
        files.writeText("$worktree/.git", "gitdir: $repository/.git/worktrees/TASK-123\n")
        files.createSymbolicLink(".git", "$worktree/AGENTS.md")

        blockProblem(RepositoryFile("$worktree/AGENTS.md", worktree))

        assertTrue(files.readText("$worktree/.git").orEmpty().startsWith("gitdir: "))
    }

    @Test
    fun `a broken link and a loop are left as they are`() {
        files.createSymbolicLink("$dotfiles/gone.json", userSettings)
        files.createSymbolicLink(userInstructions, userInstructions)
        files.createSymbolicLink("gone.md", projectInstructions.path)

        assertEquals(AgentFileProblem.BrokenLink(userSettings, "$dotfiles/gone.json"), hooksProblem(UserFile(userSettings)))
        assertEquals(AgentFileProblem.BrokenLink(userInstructions, userInstructions), blockProblem(UserFile(userInstructions)))
        assertEquals(AgentFileProblem.BrokenLink(projectInstructions.path, "gone.md"), blockProblem(projectInstructions))

        assertTrue(listOf(userSettings, userInstructions, projectInstructions.path).all(files::isSymbolicLink))
        assertFalse(files.exists("$dotfiles/gone.json"))
    }

    @Test
    fun `a broken folder link is named`() {
        files.createSymbolicLink("$dotfiles/gone", "$repository/.claude")

        assertEquals(AgentFileProblem.BrokenLink("$repository/.claude", "$dotfiles/gone"), hooksProblem(projectSettings))
    }

    @Test
    fun `a read-only file is left as it is, linked or not`() {
        files.writeText("$dotfiles/settings.json", "{}")
        files.createSymbolicLink("$dotfiles/settings.json", userSettings)
        files.writeText(projectSettings.path, "{}")
        files.readOnly += listOf("$dotfiles/settings.json", projectSettings.path)

        assertEquals(AgentFileProblem.NotWritable("$dotfiles/settings.json"), hooksProblem(UserFile(userSettings)))
        assertEquals(AgentFileProblem.NotWritable(projectSettings.path), hooksProblem(projectSettings))
        assertEquals("{}", files.readText(projectSettings.path))
    }

    @Test
    fun `a file that can't be read as text is not taken as empty`() {
        files.writeText(userInstructions, "mine")
        files.unreadable += userInstructions

        assertEquals(AgentFileProblem.Unreadable(userInstructions), blockProblem(UserFile(userInstructions)))

        files.unreadable.clear()
        assertEquals("mine", files.readText(userInstructions))
    }

    @Test
    fun `a file with nothing to change is never a problem`() {
        files.writeText("$dotfiles/settings.json", "{}")
        hooks.install(UserFile("$dotfiles/settings.json")).getOrThrow()
        files.createSymbolicLink("$dotfiles/settings.json", projectSettings.path)
        files.readOnly += "$dotfiles/settings.json"

        assertTrue(hooks.previewInstall(projectSettings).getOrThrow().isEmpty)
        assertTrue(hooks.install(projectSettings).getOrThrow().isEmpty)
    }

    @Test
    fun `a file without links has no target to name`() {
        files.writeText(userSettings, "{}")

        assertNull(hooks.previewInstall(UserFile(userSettings)).getOrThrow().linkTarget)
        assertNull(hooks.previewInstall(projectSettings).getOrThrow().linkTarget)
    }

    @Test
    fun `a target inside a repository reached through a link is named from the repository`() {
        files.createSymbolicLink("/home/dev/projects", "/work")
        files.writeText("$repository/config/claude.json", "{}")
        files.createSymbolicLink("../config/claude.json", projectSettings.path)

        assertEquals("/work/main-repo/config/claude.json", hooks.previewInstall(ClaudeCodeHooks.projectSettings("/work/main-repo")).getOrThrow().linkTarget)
    }

    @Test
    fun `a file given by path belongs to the nearest repository, if any`() {
        files.writeText("$repository/nested/.git", "gitdir: elsewhere\n")

        assertEquals(RepositoryFile("$repository/docs/AGENTS.md", repository), block.fileAt("$repository/docs/AGENTS.md"))
        assertEquals(RepositoryFile("$repository/nested/AGENTS.md", "$repository/nested"), block.fileAt("$repository/nested/AGENTS.md"))
        assertEquals(UserFile("/home/dev/AGENTS.md"), block.fileAt("/home/dev/AGENTS.md"))
    }

    @Test
    fun `a file reached through a linked folder of a repository still belongs to it`() {
        files.writeText("$dotfiles/secret.md", "secret")
        files.createSymbolicLink("$dotfiles/secret.md", "$repository/docs/AGENTS.md")
        files.createSymbolicLink("$repository/docs", "/home/dev/shortcut")

        val file = block.fileAt("/home/dev/shortcut/AGENTS.md")

        assertEquals(RepositoryFile("/home/dev/shortcut/AGENTS.md", repository), file)
        assertEquals(AgentFileProblem.LeadsOutside(file.path, "$dotfiles/secret.md", repository), blockProblem(file))
        assertEquals("secret", files.readText("$dotfiles/secret.md"))
    }

    @Test
    fun `a file whose folders don't exist yet is created with them`() {
        val path = "/elsewhere/deep/AGENTS.md"

        assertEquals(UserFile(path), block.fileAt(path))
        assertNull(block.prepareChange(UserFile(path)).getOrThrow())
        assertTrue(block.install(UserFile(path)).getOrThrow().hasBlock)
    }

    @Test
    fun `a file under something that isn't a folder is named as it was given`() {
        files.writeText("/notes", "a file")

        assertEquals(AgentFileProblem.NotWritable("/notes/deep/AGENTS.md"), blockProblem(UserFile("/notes/deep/AGENTS.md")))
    }

    @Test
    fun `a working tree that is gone holds no file`() {
        val file = RepositoryFile("/gone/repo/AGENTS.md", "/gone/repo")

        assertEquals(AgentFileProblem.LeadsOutside(file.path, file.path, file.workingTree), blockProblem(file))
    }

    @Test
    fun `a link into a worktree or a clone nested in the repository is refused`() {
        val nested = "$repository/.claude/worktrees/TASK-123"
        files.writeText("$nested/.git", "gitdir: $repository/.git/worktrees/TASK-123\n")
        files.writeText("$nested/AGENTS.md", "theirs")
        files.createSymbolicLink("$nested/AGENTS.md", projectInstructions.path)

        assertEquals(AgentFileProblem.LeadsOutside(projectInstructions.path, "$nested/AGENTS.md", repository), blockProblem(projectInstructions))

        files.writeText("$repository/clone/.git/config", "[core]\n")
        files.createSymbolicLink("$repository/clone/.git/config", projectInstructions.path)
        blockProblem(projectInstructions)
        assertEquals("[core]\n", files.readText("$repository/clone/.git/config"))
    }

    @Test
    fun `a shortcut into a repository is held to it although an outer folder is versioned too`() {
        files.createDirectory("/home/dev/.git")
        files.writeText("/home/dev/.zshrc", "mine")
        files.createSymbolicLink("/home/dev/.zshrc", "$repository/docs/AGENTS.md")
        files.createSymbolicLink("$repository/docs", "/home/dev/shortcut")

        val file = block.fileAt("/home/dev/shortcut/AGENTS.md")

        assertEquals(RepositoryFile(file.path, repository), file)
        assertEquals(AgentFileProblem.LeadsOutside(file.path, "/home/dev/.zshrc", repository), blockProblem(file))
    }

    @Test
    fun `a repository's folder linked outside is refused for a file given by path`() {
        files.createDirectory("$dotfiles/docs")
        files.createSymbolicLink("$dotfiles/docs", "$repository/docs")

        blockProblem(block.fileAt("$repository/docs/AGENTS.md"))

        assertFalse(files.exists("$dotfiles/docs/AGENTS.md"))
    }

    @Test
    fun `a repository at the root of the file system is written`() {
        val files = InMemoryFileManager().apply { createDirectory("/.git") }
        val block = AgentInstructionsBlock(files)

        assertEquals(RepositoryFile("/AGENTS.md", "/"), block.fileAt("/AGENTS.md"))
        assertTrue(block.install(block.fileAt("/AGENTS.md")).getOrThrow().hasBlock)
        files.writeText("/docs/CLAUDE.md", "# Team\n")
        files.deleteFile("/AGENTS.md")
        files.createSymbolicLink("/docs/CLAUDE.md", "/AGENTS.md")
        assertEquals("/docs/CLAUDE.md", block.prepareChange(block.fileAt("/AGENTS.md")).getOrThrow())
    }

    @Test
    fun `the folders above a file end at the root of its drive`() {
        assertEquals(listOf("/a/b", "/a", "/"), foldersAbove("/a/b/c.md").toList())
        assertEquals(listOf("S:/a", "S:/"), foldersAbove("S:/a/c.md").toList())
        assertEquals(listOf("S:\\a", "S:/"), foldersAbove("S:\\a\\c.md").toList())
        assertEquals(emptyList(), foldersAbove("c.md").toList())
    }
}
