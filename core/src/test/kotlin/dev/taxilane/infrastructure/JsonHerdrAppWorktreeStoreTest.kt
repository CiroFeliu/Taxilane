package dev.taxilane.infrastructure

import dev.taxilane.domain.io.HerdrAppWorktreeStore
import dev.taxilane.domain.model.HerdrAppCheckout
import dev.taxilane.domain.model.HerdrAppWorktrees
import dev.taxilane.domain.model.TaxilaneRemoval
import dev.taxilane.domain.model.WorktreeError
import kotlin.io.path.createTempDirectory
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class JsonHerdrAppWorktreeStoreTest {

    private val folder = createTempDirectory("herdr-app-worktrees")
    private val path = folder.resolve("herdr-app-worktrees.json")
    private val store = JsonHerdrAppWorktreeStore(path)

    @AfterTest
    fun tearDown() {
        folder.toFile().deleteRecursively()
    }

    @Test
    fun `a missing file reads as empty`() {
        assertEquals(HerdrAppWorktrees.EMPTY, store.read())
    }

    @Test
    fun `an update is read back and versioned`() {
        val state = HerdrAppWorktrees(
            folder = "/home/dev/.herdr/worktrees",
            checkouts = listOf(HerdrAppCheckout("/home/dev/.herdr/worktrees/main-repo/feature-login", "feature/login", "/home/dev/projects/main-repo")),
            pending = listOf("/home/dev/.herdr/worktrees/main-repo/fix-crash"),
            removedByTaxilane = listOf(TaxilaneRemoval("/home/dev/projects/TASK-1", 1_000)),
        )

        store.update { state }

        assertEquals(state, JsonHerdrAppWorktreeStore(path).read())
        assertTrue("\"schemaVersion\": 1" in path.readText(), path.readText())
    }

    @Test
    fun `an unreadable file reads as empty`() {
        path.writeText("not json")

        assertEquals(HerdrAppWorktrees.EMPTY, store.read())
    }

    @Test
    fun `a file missing a field of the state, a checkout or a removal reads as empty`() {
        listOf(
            """{"schemaVersion": 1, "folder": null, "checkouts": [], "pending": []}""",
            """{"schemaVersion": 1, "folder": null, "checkouts": [{"path": "/x", "branch": null}], "pending": [], "removedByTaxilane": []}""",
            """{"schemaVersion": 1, "folder": null, "checkouts": [], "pending": [], "removedByTaxilane": [{"path": "/x"}]}""",
        ).forEach { content ->
            path.writeText(content)

            assertEquals(HerdrAppWorktrees.EMPTY, store.read(), content)
        }
    }

    @Test
    fun `the default store reads empty and ignores updates`() {
        HerdrAppWorktreeStore.NONE.update { it.copy(folder = "/x") }

        assertEquals(HerdrAppWorktrees.EMPTY, HerdrAppWorktreeStore.NONE.read())
    }

    @Test
    fun `a file from a newer version is never overwritten`() {
        path.writeText("""{"schemaVersion": 9, "folder": null, "checkouts": [], "pending": [], "removedByTaxilane": []}""")

        assertFailsWith<WorktreeError.LocalFileFromNewerVersion> { store.update { HerdrAppWorktrees.EMPTY.copy(folder = "/x") } }
        assertTrue("\"schemaVersion\": 9" in path.readText())
    }
}
