package dev.taxilane.contract

import dev.taxilane.domain.FakeProcessLiveness
import dev.taxilane.domain.io.ProvisioningRecordStore
import dev.taxilane.domain.model.ProcessIdentity
import dev.taxilane.domain.model.ProvisioningState
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

abstract class ProvisioningRecordStoreContract {

    protected val liveness = FakeProcessLiveness()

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
    fun `a started provisioning is in progress until it is marked as provisioned`() {
        val worktree = linkedWorktree("TASK-1")
        assertEquals(ProvisioningState.NONE, store.provisioningState(worktree))

        store.startProvisioning(worktree)

        assertEquals(ProvisioningState.IN_PROGRESS, store.provisioningState(worktree))
        assertFalse(store.isProvisioned(worktree))

        store.markProvisioned(worktree)

        assertEquals(ProvisioningState.DONE, store.provisioningState(worktree))
    }

    @Test
    fun `a mark whose owner is gone doesn't count as provisioned`() {
        val worktree = linkedWorktree("TASK-1")
        liveness.currentProcess = ProcessIdentity(2000, null)
        store.startProvisioning(worktree)

        liveness.dead += liveness.currentProcess

        assertEquals(ProvisioningState.NONE, store.provisioningState(worktree))
        assertFalse(store.isProvisioned(worktree))
    }

    @Test
    fun `another process takes over a mark whose owner is gone`() {
        val worktree = linkedWorktree("TASK-1")
        store.startProvisioning(worktree)
        liveness.dead += liveness.currentProcess
        liveness.currentProcess = ProcessIdentity(2000, 5)

        store.startProvisioning(worktree)

        assertEquals(ProvisioningState.IN_PROGRESS, store.provisioningState(worktree))
    }

    @Test
    fun `a provisioned worktree stays so when it is provisioned again`() {
        val worktree = linkedWorktree("TASK-1")
        store.markProvisioned(worktree)

        store.startProvisioning(worktree)

        assertTrue(store.isProvisioned(worktree))
    }

    @Test
    fun `clearing the marker ends a provisioning in progress`() {
        val worktree = linkedWorktree("TASK-1")
        store.startProvisioning(worktree)

        store.clearProvisioned(worktree)

        assertEquals(ProvisioningState.NONE, store.provisioningState(worktree))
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

        assertFailsWith<IOException> { store.startProvisioning(folder) }
        assertFailsWith<IOException> { store.markProvisioned(folder) }
        assertFailsWith<IOException> { store.write(folder, mapOf("keys" to listOf("a.pem"))) }
        store.write(folder, emptyMap())
        store.clearProvisioned(folder)

        assertFalse(store.isProvisioned(folder))
        assertEquals(emptyMap(), store.read(folder))
    }

    @Test
    fun `a folder in progress is interrupted only once its owner is gone`() {
        val worktree = linkedWorktree("TASK-1")
        assertFalse(store.isInterrupted(worktree, "node_modules"))

        store.startFolder(worktree, "node_modules")
        assertFalse(store.isInterrupted(worktree, "node_modules"))

        liveness.dead += liveness.currentProcess
        assertTrue(store.isInterrupted(worktree, "node_modules"))
        assertFalse(store.isInterrupted(worktree, ".venv"))
    }

    @Test
    fun `each folder keeps its own outcome`() {
        val worktree = linkedWorktree("TASK-1")
        store.startFolder(worktree, "node_modules")
        store.endFolder(worktree, "node_modules", complete = false)

        store.startFolder(worktree, ".venv")
        store.endFolder(worktree, ".venv", complete = true)

        assertTrue(store.isInterrupted(worktree, "node_modules"))
        assertFalse(store.isInterrupted(worktree, ".venv"))

        store.endFolder(worktree, "node_modules", complete = true)
        assertFalse(store.isInterrupted(worktree, "node_modules"))
    }

    @Test
    fun `a folder without a Git admin folder can't hold folders in progress`() {
        val folder = folderWithoutAdminFolder("plain")

        assertFailsWith<IOException> { store.startFolder(folder, "node_modules") }
        store.endFolder(folder, "node_modules", complete = false)

        assertFalse(store.isInterrupted(folder, "node_modules"))
    }
}
