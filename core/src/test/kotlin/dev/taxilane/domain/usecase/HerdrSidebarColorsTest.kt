package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeHerdrClient
import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.io.HerdrClient
import dev.taxilane.domain.model.HerdrSidebarLayout
import dev.taxilane.domain.model.WorktreeError
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HerdrSidebarColorsTest {

    private val home = "/home/dev"
    private val config = "/home/dev/.config/herdr/config.toml"
    private val marker = "/home/dev/.taxilane/herdr-sidebar-colors"
    private val files = InMemoryFileManager()

    private fun colors(herdr: HerdrClient = FakeHerdrClient(), variables: Map<String, String> = emptyMap()) =
        HerdrSidebarColors(herdr, files, home, variables::get)

    @Test
    fun `the coloured layout is added once to Herdr's config and reloaded`() = runTest {
        val herdr = FakeHerdrClient()
        files.writeText(config, "[ui]\ntheme = \"dark\"\n")

        colors(herdr).addOnce()
        files.writeText(config, "[ui]\n")
        colors(herdr).addOnce()

        assertEquals("[ui]\n", files.readText(config))
        assertEquals("added", files.readText(marker))
        assertEquals(1, herdr.configReloads)
    }

    @Test
    fun `the layout keeps what the config had and creates the config when there is none`() = runTest {
        files.writeText("/custom/herdr.toml", "[ui]\ntheme = \"dark\"\n\n\n")

        colors(variables = mapOf("HERDR_CONFIG_PATH" to "/custom/herdr.toml")).addOnce()
        files.deleteFile(marker)
        colors(variables = mapOf("HERDR_CONFIG_PATH" to " ")).addOnce()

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
        assertEquals(0, herdr.configReloads)
    }

    @Test
    fun `a layout Herdr rejects or can't reload is undone and not tried again`() = runTest {
        val rejecting = FakeHerdrClient(acceptsConfig = false)
        val unreachable = object : HerdrClient by FakeHerdrClient() {
            override suspend fun reloadConfig(): Boolean = throw WorktreeError.HerdrNotInstalled
        }
        files.writeText(config, "[ui]\n")

        colors(rejecting).addOnce()
        val kept = files.readText(config)
        files.deleteFile(marker)
        files.deleteFile(config)
        colors(unreachable).addOnce()
        colors(rejecting).addOnce()

        assertEquals("[ui]\n", kept)
        assertFalse(files.exists(config))
        assertNull(files.readText(config))
        assertEquals("rejected", files.readText(marker))
        assertEquals(2, rejecting.configReloads)
    }

    @Test
    fun `the layout colours every language's labels`() {
        val block = HerdrSidebarLayout.block

        listOf("needs you", "te necesita", "done", "terminado", "in background", "en segundo plano", "working", "trabajando").forEach { assertTrue("\"$it\"" in block, it) }
        assertTrue(block.lines().none { it.trimStart().startsWith("[{") && !it.endsWith("],") && !it.endsWith("}],") })
    }
}
