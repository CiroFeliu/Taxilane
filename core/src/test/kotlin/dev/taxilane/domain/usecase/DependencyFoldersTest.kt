package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeProcessLiveness
import dev.taxilane.domain.FakeProvisioningRecordStore
import dev.taxilane.domain.InMemoryFileManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DependencyFoldersTest {

    private val worktree = "/home/dev/projects/TASK-123"
    private val files = InMemoryFileManager().also { it.createDirectory(worktree) }
    private val liveness = FakeProcessLiveness()
    private val records = FakeProvisioningRecordStore(liveness = liveness)
    private val folders = DependencyFolders(files, records)

    private fun install() = files.writeText("$worktree/node_modules/package/index.js", "x")

    private suspend fun create(succeeds: Boolean = true) = folders.creating(worktree, "node_modules", { it }) {
        yield()
        install()
        succeeds
    }

    private fun assertPresent() {
        assertTrue(folders.isPresent(worktree, "node_modules"))
        assertFalse(folders.isInterrupted(worktree, "node_modules"))
    }

    private fun assertInterrupted() {
        assertFalse(folders.isPresent(worktree, "node_modules"))
        assertTrue(folders.isInterrupted(worktree, "node_modules"))
    }

    @Test
    fun `a missing folder is neither present nor interrupted`() {
        records.endFolder(worktree, "node_modules", complete = false)

        assertFalse(folders.isPresent(worktree, "node_modules"))
        assertFalse(folders.isInterrupted(worktree, "node_modules"))
    }

    @Test
    fun `a folder whose creation ended is present`() = runTest {
        create()
        liveness.dead += liveness.currentProcess

        assertPresent()
    }

    @Test
    fun `a folder a running process is creating is left to it`() {
        records.startFolder(worktree, "node_modules")
        install()

        assertPresent()
    }

    @Test
    fun `a folder whose creation was killed is interrupted until it is created again`() = runTest {
        records.startFolder(worktree, "node_modules")
        install()
        liveness.dead += liveness.currentProcess
        assertInterrupted()

        create(succeeds = false)
        assertInterrupted()

        create()
        assertPresent()
    }

    @Test
    fun `a failed first creation that leaves its folder is interrupted until it is created again`() = runTest {
        create(succeeds = false)
        assertInterrupted()

        create()
        assertPresent()
    }

    @Test
    fun `a folder installed by hand after a failed creation that left none is present`() = runTest {
        folders.creating(worktree, "node_modules", { it }) { false }
        install()

        assertPresent()
    }

    @Test
    fun `a cancelled or failed creation is interrupted in the same process too`() = runTest {
        listOf(CancellationException("closed"), IOException("disk full")).forEach { error ->
            assertFailsWith(error::class) {
                folders.creating<Boolean>(worktree, "node_modules", { it }) {
                    install()
                    throw error
                }
            }

            assertInterrupted()
        }
    }
}
