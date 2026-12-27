package dev.taxilane.cli.e2e

import org.junit.Assume.assumeNoException
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.isSymbolicLink
import kotlin.io.path.readText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LinkedAgentFilesEndToEndTest {

    private val sandbox = Sandbox()
    private val home = sandbox.home
    private val codexHome = home.resolve(".codex")
    private val environment = mapOf("CODEX_HOME" to codexHome.toString())

    @AfterTest
    fun cleanUp() = sandbox.close()

    private fun link(link: Path, target: Path) {
        try {
            link.parent.createDirectories()
            Files.createSymbolicLink(link, target)
        } catch (error: IOException) {
            assumeNoException(error)
        }
    }

    private fun succeeds(vararg arguments: String) =
        sandbox.taxilane(home, *arguments, environment = environment).also { check(it.exitCode == 0) { it.describe() } }

    @Test
    fun `hooks and the guide block go in and out of dotfiles through their links`() {
        val dotfiles = home.resolve("dotfiles")
        val settingsTarget = sandbox.write(dotfiles, "settings.json", "{\n  \"model\": \"opus\"\n}\n")
        val instructionsTarget = sandbox.write(dotfiles, "AGENTS.md", "# Mine\n")
        val settings = home.resolve(".claude/settings.json")
        val instructions = codexHome.resolve("AGENTS.md")
        link(settings, settingsTarget)
        link(instructions, instructionsTarget)

        succeeds("hooks", "install", "--yes")
        succeeds("guide", "install", "--agent", "codex", "--yes")

        assertTrue("taxilane hook" in settingsTarget.readText())
        assertTrue("taxilane:guide" in instructionsTarget.readText())

        succeeds("hooks", "uninstall", "--yes")
        succeeds("guide", "uninstall", "--agent", "codex", "--yes")

        assertFalse("taxilane" in settingsTarget.readText())
        assertEquals("# Mine\n", instructionsTarget.readText())
        assertTrue(settings.isSymbolicLink() && instructions.isSymbolicLink())
    }

    @Test
    fun `a repository's link can't take the hooks outside it`() {
        val repository = sandbox.repository("main-repo")
        val outside = sandbox.write(home, "private.json", "{}\n")
        val settings = repository.resolve(".claude/settings.json")
        link(settings, outside)

        val result = sandbox.taxilane(repository, "hooks", "install", "--project", "--yes")

        assertEquals(1, result.exitCode, result.describe())
        assertTrue("private.json" in result.stderr, result.describe())
        assertEquals("{}\n", outside.readText())
        assertTrue(settings.isSymbolicLink())
    }
}
