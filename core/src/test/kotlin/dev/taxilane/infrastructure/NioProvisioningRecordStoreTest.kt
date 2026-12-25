package dev.taxilane.infrastructure

import dev.taxilane.domain.FakeProcessLiveness
import dev.taxilane.domain.io.ProvisioningRecordStore
import java.nio.file.Files
import kotlin.io.path.createDirectories
import kotlin.io.path.createTempDirectory
import kotlin.io.path.exists
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.assertFails
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NioProvisioningRecordStoreTest {

    private val root = createTempDirectory("provisioning-record-test")
    private val adminDirectory = root.resolve("main-repo/.git/worktrees/TASK-123").createDirectories()
    private val worktree = root.resolve("TASK-123").createDirectories().also {
        it.resolve(".git").writeText("gitdir: ${adminDirectory}\n")
    }
    private val store = NioProvisioningRecordStore(FakeProcessLiveness())

    @AfterTest
    fun tearDown() {
        root.toFile().deleteRecursively()
    }

    @Test
    fun `writes the record in the worktree's admin folder and reads it back`() {
        store.write(worktree.toString(), mapOf("keys" to listOf("a.pem", "ci/b.pem")))

        assertTrue(adminDirectory.resolve("taxilane-provisioning.json").exists())
        assertFalse(worktree.resolve("taxilane-provisioning.json").exists())
        assertEquals(mapOf("keys" to listOf("a.pem", "ci/b.pem")), store.read(worktree.toString()))
    }

    @Test
    fun `resolves a relative gitdir`() {
        worktree.resolve(".git").writeText("gitdir: ../main-repo/.git/worktrees/TASK-123\n")

        store.write(worktree.toString(), mapOf("keys" to listOf("a.pem")))

        assertEquals(mapOf("keys" to listOf("a.pem")), store.read(worktree.toString()))
    }

    @Test
    fun `an empty record removes the file`() {
        store.write(worktree.toString(), mapOf("keys" to listOf("a.pem")))

        store.write(worktree.toString(), emptyMap())

        assertFalse(adminDirectory.resolve("taxilane-provisioning.json").exists())
        assertEquals(emptyMap(), store.read(worktree.toString()))
    }

    @Test
    fun `a missing or unreadable record is empty`() {
        assertEquals(emptyMap(), store.read(worktree.toString()))
        Files.writeString(adminDirectory.resolve("taxilane-provisioning.json"), "{ not json")

        assertEquals(emptyMap(), store.read(worktree.toString()))
        assertEquals(emptyMap(), store.read(root.resolve("missing").toString()))
    }

    @Test
    fun `marks a worktree as provisioned in its admin folder`() {
        store.markProvisioned(worktree.toString())

        assertTrue(adminDirectory.resolve("taxilane-provisioned").exists())
    }

    @Test
    fun `an empty marker from an earlier version and an unreadable one count as provisioned`() {
        listOf("", "{ not json", "{}").forEach { text ->
            adminDirectory.resolve("taxilane-provisioned").writeText(text)

            assertTrue(store.isProvisioned(worktree.toString()), text)
        }
    }

    @Test
    fun `a finished provisioning leaves the empty marker earlier versions read`() {
        store.startProvisioning(worktree.toString())
        store.markProvisioned(worktree.toString())

        assertEquals("", Files.readString(adminDirectory.resolve("taxilane-provisioned")))
    }

    @Test
    fun `the NONE store never marks a worktree`() {
        val none = ProvisioningRecordStore.NONE
        none.startProvisioning(worktree.toString())
        none.startFolder(worktree.toString(), "node_modules")
        none.endFolder(worktree.toString(), "node_modules", complete = false)
        assertFalse(none.isInterrupted(worktree.toString(), "node_modules"))
        none.markProvisioned(worktree.toString())
        none.clearProvisioned(worktree.toString())

        assertFalse(none.isProvisioned(worktree.toString()))
    }

    @Test
    fun `a record without local folders or a git file without gitdir reads as empty`() {
        adminDirectory.resolve("taxilane-provisioning.json").writeText("""{ "other": {} }""")
        assertEquals(emptyMap(), store.read(worktree.toString()))

        worktree.resolve(".git").writeText("not a pointer\n")
        assertEquals(emptyMap(), store.read(worktree.toString()))
    }

    @Test
    fun `records of the wrong shape read as empty and clearing a folder without a Git admin folder does nothing`() {
        val record = adminDirectory.resolve("taxilane-provisioning.json")
        listOf("[1]", "{}", """{"localFolders":[]}""").forEach { text ->
            record.writeText(text)
            assertEquals(emptyMap(), store.read(worktree.toString()), text)
        }
        record.writeText("""{"localFolders":{"keys":"x","certs":["a.pem",1,{}]}}""")
        assertEquals(mapOf("certs" to listOf("a.pem")), store.read(worktree.toString()))

        store.write(root.toString(), emptyMap())
        val emptyGitdir = root.resolve("EMPTY").createDirectories().also { it.resolve(".git").writeText("gitdir: \n") }
        assertEquals(emptyMap(), store.read(emptyGitdir.toString()))
        val noAdmin = root.resolve("NO-ADMIN").createDirectories().also { it.resolve(".git").writeText("gitdir: ../missing\n") }
        assertEquals(emptyMap(), store.read(noAdmin.toString()))
    }

    private val legacyRecord = adminDirectory.resolve("shogunai-provisioning.json")

    @Test
    fun `a record written by ShogunAi is read and replaced by the new name on write`() {
        legacyRecord.writeText("""{"localFolders": {"keys": ["a.pem"]}}""")

        assertEquals(mapOf("keys" to listOf("a.pem")), store.read(worktree.toString()))
        store.write(worktree.toString(), mapOf("keys" to listOf("a.pem", "b.pem")))

        assertFalse(legacyRecord.exists())
        assertEquals(mapOf("keys" to listOf("a.pem", "b.pem")), store.read(worktree.toString()))
    }

    @Test
    fun `an empty record removes the ShogunAi one too`() {
        legacyRecord.writeText("""{"localFolders": {"keys": ["a.pem"]}}""")

        store.write(worktree.toString(), emptyMap())

        assertFalse(legacyRecord.exists())
        assertEquals(emptyMap(), store.read(worktree.toString()))
    }

    @Test
    fun `a failed write leaves no temporary file behind`() {
        blockWithNonEmptyFolder(adminDirectory.resolve("taxilane-provisioning.json"))

        assertFails { store.write(worktree.toString(), mapOf("keys" to listOf("a.pem"))) }

        assertEquals(emptyList(), temporaryFilesIn(adminDirectory))
    }
}
