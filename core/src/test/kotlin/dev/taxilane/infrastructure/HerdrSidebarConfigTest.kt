package dev.taxilane.infrastructure

import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.io.SymbolicLinksNotSupported
import dev.taxilane.domain.model.HerdrSidebarLayout
import dev.taxilane.domain.usecase.HerdrSidebarColors
import java.io.File
import java.nio.file.AccessDeniedException
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import kotlinx.coroutines.test.runTest
import org.junit.Assume.assumeTrue
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HerdrSidebarConfigTest {

    private val home = Files.createTempDirectory("herdr-sidebar").toRealPath().toFile()
    private val files = NioFileManager()

    @AfterTest
    fun cleanUp() {
        home.deleteRecursively()
    }

    private fun colors(environment: Map<String, String> = emptyMap()) =
        HerdrSidebarColors(FakeHerdrClient(), HerdrConfigFile(environment::get, home.path, "Mac OS X"), files, home.path)

    @Test
    fun `the colours go to the config under XDG_CONFIG_HOME and create no other`() = runTest {
        val config = File(home, "xdg/herdr/config.toml")
        files.writeText(config.path, "[ui]\n")

        colors(mapOf("XDG_CONFIG_HOME" to File(home, "xdg").path)).addOnce()

        assertEquals("[ui]\n\n${HerdrSidebarLayout.block}\n", config.readText())
        assertFalse(File(home, ".config").exists())
    }

    @Test
    fun `a config linked to a dotfiles repository stays linked and its target gets the colours`() = runTest {
        val target = File(home, "dotfiles/herdr.toml")
        val config = File(home, ".config/herdr/config.toml")
        files.writeText(target.path, "[ui]\n")
        val shared = PosixFilePermissions.fromString("rw-r--r--")
        val posix = runCatching { Files.setPosixFilePermissions(target.toPath(), shared) }.isSuccess
        try {
            files.createSymbolicLink(target.path, config.path)
        } catch (_: SymbolicLinksNotSupported) {
            assumeTrue("symbolic links are not supported here", false)
        }

        colors().addOnce()

        assertTrue(files.isSymbolicLinkTo(config.path, target.path))
        assertEquals("[ui]\n\n${HerdrSidebarLayout.block}\n", target.readText())
        if (posix) assertEquals(shared, Files.getPosixFilePermissions(target.toPath()))
    }

    @Test
    fun `a read-only config is left as it is`() = runTest {
        val config = File(home, ".config/herdr/config.toml")
        files.writeText(config.path, "[ui]\n")
        assumeTrue(config.setWritable(false) && !config.canWrite())

        assertFailsWith<AccessDeniedException> { colors().addOnce() }

        assertEquals("[ui]\n", config.readText())
        assertFalse(File(home, ".taxilane").exists())
    }
}
