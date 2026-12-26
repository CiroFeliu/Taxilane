package dev.taxilane.infrastructure

import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.io.SymbolicLinksNotSupported
import dev.taxilane.domain.model.HerdrSidebarLayout
import dev.taxilane.domain.usecase.HerdrSidebarColors
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import kotlinx.coroutines.test.runTest
import org.junit.Assume.assumeTrue
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HerdrSidebarConfigTest {

    private val home = Files.createTempDirectory("herdr-sidebar").toRealPath().toFile()
    private val files = NioFileManager()
    private val herdr = FakeHerdrClient()
    private val readOnlyNotices = mutableListOf<String>()

    @AfterTest
    fun cleanUp() {
        home.deleteRecursively()
    }

    private fun colors(environment: Map<String, String> = emptyMap()) =
        HerdrSidebarColors(herdr, HerdrConfigFile(environment::get, home.path, "Mac OS X"), files, home.path) { readOnlyNotices += it }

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
        link(target, config)

        colors().addOnce()

        assertTrue(files.isSymbolicLinkTo(config.path, target.path))
        assertEquals("[ui]\n\n${HerdrSidebarLayout.block}\n", target.readText())
        if (posix) assertEquals(shared, Files.getPosixFilePermissions(target.toPath()))
    }

    @Test
    fun `a read-only config, linked or not, is left as it is with one notice and no reload`() = runTest {
        val target = File(home, "store/herdr.toml")
        files.writeText(target.path, "[ui]\n")
        assumeTrue(target.setWritable(false) && !target.canWrite())
        val linked = File(home, ".config/herdr/config.toml")
        val direct = mapOf("HERDR_CONFIG_PATH" to target.path)

        repeat(3) { colors(direct).addOnce() }
        val directNotices = readOnlyNotices.toList()
        File(home, ".taxilane").deleteRecursively()
        link(target, linked)
        repeat(3) { colors().addOnce() }

        assertEquals(listOf(target.path), directNotices)
        assertEquals(listOf(target.path, linked.path), readOnlyNotices)
        assertEquals("[ui]\n", target.readText())
        assertTrue(files.isSymbolicLinkTo(linked.path, target.path))
        assertEquals(0, herdr.configReloads)
    }

    private fun link(target: File, link: File) {
        try {
            files.createSymbolicLink(target.path, link.path)
        } catch (_: SymbolicLinksNotSupported) {
            assumeTrue("symbolic links are not supported here", false)
        }
    }
}
