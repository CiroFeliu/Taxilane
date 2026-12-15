package dev.taxilane.contract

import dev.taxilane.domain.io.ProvisioningRecordStore
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

abstract class ProvisioningRecordStoreContract {

    abstract val store: ProvisioningRecordStore

    abstract fun linkedWorktree(name: String): String

    abstract fun folderWithoutAdminFolder(name: String): String

    @Test
    fun `a written record is read back`() {
        val worktree = linkedWorktree("TASK-1")

        store.write(worktree, mapOf("keys" to listOf("a.pem", "ci/b.pem")))

        assertEquals(mapOf("keys" to listOf("a.pem", "ci/b.pem")), store.read(worktree))
    }

    @Test
    fun `an empty record clears the previous one`() {
        val worktree = linkedWorktree("TASK-1")
        store.write(worktree, mapOf("keys" to listOf("a.pem")))

        store.write(worktree, emptyMap())

        assertEquals(emptyMap(), store.read(worktree))
    }

    @Test
    fun `marking is idempotent and only marks that worktree`() {
        val worktree = linkedWorktree("TASK-1")
        val other = linkedWorktree("TASK-2")
        assertFalse(store.isProvisioned(worktree))

        store.markProvisioned(worktree)
        store.markProvisioned(worktree)

        assertTrue(store.isProvisioned(worktree))
        assertFalse(store.isProvisioned(other))
    }

    @Test
    fun `clearing the marker unmarks only that worktree`() {
        val worktree = linkedWorktree("TASK-1")
        val other = linkedWorktree("TASK-2")
        store.markProvisioned(worktree)
        store.markProvisioned(other)

        store.clearProvisioned(worktree)
        store.clearProvisioned(worktree)

        assertFalse(store.isProvisioned(worktree))
        assertTrue(store.isProvisioned(other))
    }

    @Test
    fun `the marker survives an empty record`() {
        val worktree = linkedWorktree("TASK-1")
        store.markProvisioned(worktree)

        store.write(worktree, emptyMap())

        assertTrue(store.isProvisioned(worktree))
    }

    @Test
    fun `a folder without a Git admin folder can't be marked or hold a record`() {
        val folder = folderWithoutAdminFolder("plain")

        assertFailsWith<IOException> { store.markProvisioned(folder) }
        assertFailsWith<IOException> { store.write(folder, mapOf("keys" to listOf("a.pem"))) }
        store.write(folder, emptyMap())
        store.clearProvisioned(folder)

        assertFalse(store.isProvisioned(folder))
        assertEquals(emptyMap(), store.read(folder))
    }
}
