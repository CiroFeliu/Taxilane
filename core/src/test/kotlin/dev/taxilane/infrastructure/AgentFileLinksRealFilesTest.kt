package dev.taxilane.infrastructure

import dev.taxilane.domain.model.AgentFileFailure
import dev.taxilane.domain.model.AgentFileProblem
import dev.taxilane.domain.model.HooksInstallState
import dev.taxilane.domain.model.UserFile
import dev.taxilane.domain.usecase.AgentInstructionsBlock
import dev.taxilane.domain.usecase.ClaudeCodeHooks
import org.junit.Assume.assumeNoException
import org.junit.Assume.assumeTrue
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import kotlin.io.path.createDirectories
import kotlin.io.path.createTempDirectory
import kotlin.io.path.exists
import kotlin.io.path.isSymbolicLink
import kotlin.io.path.readBytes
import kotlin.io.path.readText
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AgentFileLinksRealFilesTest {

    private val root: Path = createTempDirectory("agent-file-links").toRealPath()
    private val dotfiles = root.resolve("dotfiles").createDirectories()
    private val home = root.resolve("home").createDirectories()
    private val repository = root.resolve("main-repo").also { it.resolve(".git").createDirectories() }
    private val files = NioFileManager()
    private val hooks = ClaudeCodeHooks(files)
    private val block = AgentInstructionsBlock(files)

    @AfterTest
    fun deleteFolder() = files.deleteRecursively(root.toString())

    private fun link(link: Path, target: Path) {
        try {
            link.parent.createDirectories()
            Files.createSymbolicLink(link, target)
        } catch (error: IOException) {
            assumeNoException(error)
        }
    }

    @Test
    fun `hooks written through a chain keep both links and the target's permissions`() {
        val target = dotfiles.resolve("settings.json").apply { writeText("{}\n") }
        val posix = Files.getFileStore(target).supportsFileAttributeView("posix")
        if (posix) Files.setPosixFilePermissions(target, PosixFilePermissions.fromString("rw-r--r--"))
        val middle = home.resolve("middle.json")
        val settings = home.resolve(".claude/settings.json")
        link(middle, target)
        link(settings, middle)

        hooks.install(UserFile(settings.toString())).getOrThrow()

        assertTrue(settings.isSymbolicLink() && middle.isSymbolicLink())
        assertEquals(HooksInstallState.INSTALLED, hooks.status(target.toString()).getOrThrow().state)
        if (posix) assertEquals("rw-r--r--", PosixFilePermissions.toString(Files.getPosixFilePermissions(target)))
    }

    @Test
    fun `a repository's linked folder can't take the hooks outside`() {
        val outside = dotfiles.resolve("claude").createDirectories()
        link(repository.resolve(".claude"), outside)

        val failure = assertFailsWith<AgentFileFailure> { hooks.install(ClaudeCodeHooks.projectSettings(repository.toString())).getOrThrow() }

        assertTrue(failure.problem is AgentFileProblem.LeadsOutside)
        assertFalse(outside.resolve("settings.json").exists())
    }

    @Test
    fun `the block follows a link inside the repository`() {
        val claude = repository.resolve("CLAUDE.md").apply { writeText("# Team\n") }
        val agents = repository.resolve("AGENTS.md")
        link(agents, Path.of("CLAUDE.md"))

        block.install(block.fileAt(agents.toString())).getOrThrow()

        assertTrue(agents.isSymbolicLink())
        assertTrue(claude.readText().startsWith("# Team\n\n<!-- taxilane:guide"))
    }

    @Test
    fun `a loop and a broken link stay`() {
        val loop = home.resolve("AGENTS.md")
        val broken = home.resolve("GEMINI.md")
        link(loop, loop)
        link(broken, dotfiles.resolve("gone.md"))

        listOf(loop, broken).forEach { path ->
            val failure = assertFailsWith<AgentFileFailure> { block.install(UserFile(path.toString())).getOrThrow() }
            assertTrue(failure.problem is AgentFileProblem.BrokenLink)
            assertTrue(path.isSymbolicLink())
        }
        assertFalse(dotfiles.resolve("gone.md").exists())
    }

    @Test
    fun `a link to a read-only file stays with its target`() {
        val target = dotfiles.resolve("settings.json").apply { writeText("{}\n") }
        assumeTrue(target.toFile().setWritable(false) && !target.toFile().canWrite())
        val settings = home.resolve(".claude/settings.json")
        link(settings, target)

        val failure = assertFailsWith<AgentFileFailure> { hooks.install(UserFile(settings.toString())).getOrThrow() }

        assertTrue(failure.problem is AgentFileProblem.NotWritable)
        assertTrue(settings.isSymbolicLink())
        assertEquals("{}\n", target.readText())
    }

    @Test
    fun `instructions that aren't UTF-8 are kept byte for byte`() {
        val latin = byteArrayOf('c'.code.toByte(), 'a'.code.toByte(), 'f'.code.toByte(), 0xE9.toByte())
        val instructions = home.resolve("AGENTS.md").apply { writeBytes(latin) }

        val failure = assertFailsWith<AgentFileFailure> { block.install(UserFile(instructions.toString())).getOrThrow() }

        assertTrue(failure.problem is AgentFileProblem.Unreadable)
        assertContentEquals(latin, instructions.readBytes())
    }
}
