package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.FakeHerdrConfigSource
import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.HerdrClient
import dev.taxilane.domain.model.HerdrSidebarLayout
import dev.taxilane.domain.model.WorktreeError
import java.io.IOException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HerdrSidebarColorsTest {

    private val home = "/home/dev"
    private val config = "/home/dev/.config/herdr/config.toml"
    private val marker = "/home/dev/.taxilane/herdr-sidebar-colors"
    private val files = InMemoryFileManager()

    private fun colors(herdr: HerdrClient = FakeHerdrClient(), path: String = config) =
        HerdrSidebarColors(herdr, FakeHerdrConfigSource(config = path), files, home)

    private fun answering(answers: List<Boolean?>): HerdrClient {
        val remaining = ArrayDeque(answers)
        return object : HerdrClient by FakeHerdrClient() {
            override suspend fun reloadConfig(): Boolean = remaining.removeFirst() ?: throw WorktreeError.HerdrNotInstalled
        }
    }

    @Test
    fun `the coloured layout is added once to Herdr's config and reloaded`() = runTest {
        val herdr = FakeHerdrClient()
        files.writeText(config, "[ui]\ntheme = \"dark\"\n")

        colors(herdr).addOnce()
        files.writeText(config, "[ui]\n")
        colors(herdr).addOnce()

        assertEquals("[ui]\n", files.readText(config))
        assertEquals("added", files.readText(marker))
        assertEquals(2, herdr.configReloads)
    }

    @Test
    fun `the layout keeps what the config had and creates the config when there is none`() = runTest {
        files.writeText("/custom/herdr.toml", "[ui]\ntheme = \"dark\"\n\n\n")

        colors(path = "/custom/herdr.toml").addOnce()
        files.deleteFile(marker)
        colors().addOnce()

        assertEquals("[ui]\ntheme = \"dark\"\n\n${HerdrSidebarLayout.block}\n", files.readText("/custom/herdr.toml"))
        assertEquals("${HerdrSidebarLayout.block}\n", files.readText(config))
    }

    @Test
    fun `a config that already lays out the sidebar is left alone`() = runTest {
        val herdr = FakeHerdrClient()
        val own = "# sidebar notes\n[ui.sidebar.agents]\nrows = [[\"agent\"]]\n"
        files.writeText(config, own)

        colors(herdr).addOnce()

        assertEquals(own, files.readText(config))
        assertEquals("skipped", files.readText(marker))
        assertEquals(1, herdr.configReloads)
    }

    @Test
    fun `a layout Herdr rejects is undone and not tried again`() = runTest {
        val rejecting = FakeHerdrClient(acceptsConfig = false)
        files.writeText(config, "[ui]\n")

        colors(rejecting).addOnce()
        val kept = files.readText(config)
        files.deleteFile(marker)
        files.deleteFile(config)
        colors(rejecting).addOnce()
        colors(rejecting).addOnce()

        assertEquals("[ui]\n", kept)
        assertFalse(files.exists(config))
        assertEquals("rejected", files.readText(marker))
        assertEquals(6, rejecting.configReloads)
    }

    @Test
    fun `while Herdr doesn't answer the config is never written and the next report tries again`() = runTest {
        files.writeText(config, "[ui]\n")
        val writtenAt = files.lastModifiedMillis(config)

        colors(answering(listOf(null))).addOnce()
        val untouched = files.lastModifiedMillis(config)
        val marked = files.exists(marker)
        colors().addOnce()

        assertEquals(writtenAt, untouched)
        assertFalse(marked)
        assertEquals("[ui]\n\n${HerdrSidebarLayout.block}\n", files.readText(config))
        assertEquals("added", files.readText(marker))
    }

    @Test
    fun `a reload that fails after adding the layout is undone and tried again at the next report`() = runTest {
        files.writeText(config, "[ui]\n")

        colors(answering(listOf(true, null, true))).addOnce()
        val kept = files.readText(config)
        val marked = files.exists(marker)
        colors().addOnce()

        assertEquals("[ui]\n", kept)
        assertFalse(marked)
        assertEquals("added", files.readText(marker))
    }

    @Test
    fun `undoing the layout keeps what the user saved meanwhile, or the config they removed`() = runTest {
        var edit: () -> Unit = { files.writeText(config, files.readText(config) + "[keys]\n") }
        val herdr = object : HerdrClient by FakeHerdrClient() {
            private var reloads = 0
            override suspend fun reloadConfig(): Boolean {
                if (++reloads % 3 == 2) edit()
                return reloads % 3 == 1
            }
        }

        colors(herdr).addOnce()
        val edited = files.readText(config)
        files.deleteFile(marker)
        edit = { files.deleteFile(config) }
        colors(herdr).addOnce()

        assertEquals("[keys]\n", edited)
        assertFalse(files.exists(config))
    }

    @Test
    fun `a layout left by an interrupted report is kept when Herdr applies it and removed when it doesn't`() = runTest {
        val left = "[ui]\n\n${HerdrSidebarLayout.block}\n"
        files.writeText(config, left)

        colors().addOnce()
        val applied = files.readText(config) to files.readText(marker)
        files.deleteFile(marker)
        colors(FakeHerdrClient(acceptsConfig = false)).addOnce()

        assertEquals(left to "added", applied)
        assertEquals("[ui]\n\n", files.readText(config))
        assertEquals("rejected", files.readText(marker))
    }

    @Test
    fun `a reload that hangs counts as unanswered after a few seconds`() = runTest {
        val hanging = object : HerdrClient by FakeHerdrClient() {
            override suspend fun reloadConfig(): Boolean = awaitCancellation()
        }

        colors(hanging).addOnce()

        assertEquals(5_000, testScheduler.currentTime)
        assertFalse(files.exists(config))
        assertFalse(files.exists(marker))
    }

    @Test
    fun `another session's report during the trial doesn't stop the retry`() = runTest {
        var reloads = 0
        val herdr = object : HerdrClient by FakeHerdrClient() {
            override suspend fun reloadConfig(): Boolean {
                if (++reloads == 2) colors().addOnce()
                return if (reloads == 1) true else throw WorktreeError.HerdrNotInstalled
            }
        }

        colors(herdr).addOnce()

        assertFalse(files.exists(config))
        assertFalse(files.exists(marker))
    }

    @Test
    fun `what the user saves while Herdr reloads is kept`() = runTest {
        fun saving(edit: () -> Unit) = object : HerdrClient by FakeHerdrClient() {
            private var saved = false
            override suspend fun reloadConfig(): Boolean {
                if (!saved) edit()
                saved = true
                return true
            }
        }
        files.writeText(config, "[ui]\n")

        colors(saving { files.unreadable += config }).addOnce()
        val marked = files.exists(marker)
        files.unreadable.clear()
        colors(saving { files.writeText(config, "[keys]\n") }).addOnce()

        assertFalse(marked)
        assertEquals("[keys]\n\n${HerdrSidebarLayout.block}\n", files.readText(config))
    }

    @Test
    fun `a config that can't be read or is a broken link is left alone`() = runTest {
        val herdr = FakeHerdrClient()
        files.writeText(config, "[ui]\n")
        files.unreadable += config
        files.createSymbolicLink("/dotfiles/gone.toml", "/linked/config.toml")

        colors(herdr).addOnce()
        colors(herdr, path = "/linked/config.toml").addOnce()
        files.unreadable.clear()

        assertEquals("[ui]\n", files.readText(config))
        assertTrue(files.isSymbolicLink("/linked/config.toml"))
        assertFalse(files.exists("/dotfiles/gone.toml"))
        assertFalse(files.exists(marker))
        assertEquals(0, herdr.configReloads)
    }

    @Test
    fun `a config that can't be written is left alone and tried again at the next report`() = runTest {
        val readOnly = object : FileManager by files {
            override fun writeTextThroughLink(path: String, text: String) = throw IOException("busy")
        }
        files.writeText(config, "[ui]\n")

        assertFailsWith<IOException> { HerdrSidebarColors(FakeHerdrClient(), FakeHerdrConfigSource(), readOnly, home).addOnce() }
        val kept = files.readText(config)
        val marked = files.exists(marker)
        colors().addOnce()

        assertEquals("[ui]\n", kept)
        assertFalse(marked)
        assertEquals("added", files.readText(marker))
    }

    @Test
    fun `the layout colours every language's labels`() {
        val block = HerdrSidebarLayout.block

        listOf("needs you", "te necesita", "done", "terminado", "in background", "en segundo plano", "working", "trabajando").forEach { assertTrue("\"$it\"" in block, it) }
        assertTrue(block.lines().none { it.trimStart().startsWith("[{") && !it.endsWith("],") && !it.endsWith("}],") })
    }
}
