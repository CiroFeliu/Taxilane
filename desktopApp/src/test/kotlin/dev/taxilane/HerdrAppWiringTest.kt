package dev.taxilane

import dev.taxilane.domain.FakeHerdrAppClient
import dev.taxilane.domain.FakeHerdrAppConfigSource
import dev.taxilane.domain.io.HerdrAppConfigSource
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.usecase.HerdrAppFolder
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HerdrAppWiringTest {

    private val installed = FakeHerdrAppClient()

    @Test
    fun `the app's folder is in use only when the Herdr app is the runner in use`() = runTest {
        val config = FakeHerdrAppConfigSource("/home/dev/.herdr/worktrees")

        assertEquals(HerdrAppFolder("/home/dev/.herdr/worktrees", inUse = true), herdrAppFolder(config, installed, RunnerId.HERDR_APP))
        assertEquals(HerdrAppFolder("/home/dev/.herdr/worktrees", inUse = false), herdrAppFolder(config, installed, RunnerId.HERDR))
        assertEquals(HerdrAppFolder("/home/dev/.herdr/worktrees", inUse = false), herdrAppFolder(config, installed, null))
    }

    @Test
    fun `no folder or an unreadable one gives none`() = runTest {
        assertNull(herdrAppFolder(HerdrAppConfigSource.NONE, installed, RunnerId.HERDR_APP))
        assertNull(herdrAppFolder(FakeHerdrAppConfigSource(), FakeHerdrAppClient(installed = false), RunnerId.HERDR_APP))
        assertNull(herdrAppFolder(object : HerdrAppConfigSource { override fun worktreesRoot(): String = error("unreadable") }, installed, RunnerId.HERDR_APP))
    }
}
