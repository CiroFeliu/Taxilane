package dev.taxilane.infrastructure

import dev.taxilane.domain.io.ComposeRegistryEntry
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import org.junit.Assume.assumeTrue
import kotlin.io.path.createDirectories
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.io.path.deleteIfExists
import kotlin.io.path.exists
import kotlin.test.assertFalse
import kotlin.test.assertFails
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class JsonComposeProjectRegistryTest {

    private val home: Path = Files.createTempDirectory("compose-registry-home")
    private val storage = home.resolve(".taxilane").resolve("compose-projects.json")
    private val registry = JsonComposeProjectRegistry(storage)
    private val repository = home.resolve("main-repo").also { it.createDirectories() }.toString()
    private val sibling = home.resolve("main-repo-api").also { it.createDirectories() }.toString()
    private val task9 = ComposeRegistryEntry("main-repo-task-9", "$repository-worktrees/TASK-9")

    @Test
    fun `nothing is recorded before the first record`() {
        assertEquals(emptyList(), registry.entries(repository))
    }

    @Test
    fun `recorded names are kept per repository and survive a new instance`() {
        registry.record(repository, task9)
        registry.record(repository, task9)

        assertEquals(listOf(task9), JsonComposeProjectRegistry(storage).entries(repository))
        assertEquals(emptyList(), registry.entries(sibling))
    }

    @Test
    fun `a file that holds one worktree per project gains the project's other worktrees`() {
        storage.parent.createDirectories()
        val key = Json.encodeToString(Path.of(repository).toRealPath().toString())
        storage.writeText("""{"repositories":{$key:[{"project":"shared-stack","worktreePath":"/worktrees/TASK-1"}]}}""")

        registry.record(repository, ComposeRegistryEntry("shared-stack", "/worktrees/TASK-2"))

        assertEquals(
            listOf(ComposeRegistryEntry("shared-stack", "/worktrees/TASK-1"), ComposeRegistryEntry("shared-stack", "/worktrees/TASK-2")),
            JsonComposeProjectRegistry(storage).entries(repository),
        )
    }

    @Test
    fun `forgetting a repository's last entry removes the repository`() {
        registry.record(repository, task9)

        registry.forget(repository, setOf(task9))

        assertTrue(!storage.readText().contains("main-repo"))
    }

    @Test
    fun `dropped names disappear and an empty repository is removed`() {
        val task1 = ComposeRegistryEntry("main-repo-task-1", "$repository-worktrees/TASK-1")
        registry.record(repository, task9)
        registry.record(repository, task1)

        registry.drop(repository, setOf("main-repo-task-9"))
        assertEquals(listOf(task1), registry.entries(repository))

        registry.drop(repository, setOf("main-repo-task-1"))
        assertTrue(!storage.readText().contains("main-repo-task"))
    }

    @Test
    fun `a broken file reads as empty and is replaced by the next write`() {
        storage.parent.createDirectories()
        storage.writeText("{ not json")

        assertEquals(emptyList(), registry.entries(repository))
        registry.record(repository, task9)

        assertEquals(listOf(task9), JsonComposeProjectRegistry(storage).entries(repository))
    }

    @Test
    fun `names recorded by other repositories are reported as recorded elsewhere`() {
        registry.record(repository, task9)
        registry.record(sibling, ComposeRegistryEntry("main-repo-api-task-1", "$sibling-worktrees/TASK-1"))

        assertEquals(setOf("main-repo-api-task-1"), registry.recordedElsewhere(repository))
        assertEquals(setOf("main-repo-task-9"), registry.recordedElsewhere(sibling))
    }

    @Test
    fun `names recorded by a repository whose folder is gone aren't recorded elsewhere`() {
        val moved = home.resolve("moved").also { it.createDirectories() }
        registry.record(moved.toString(), ComposeRegistryEntry("main-repo-task-9", "$moved-worktrees/TASK-9"))
        assertEquals(setOf("main-repo-task-9"), registry.recordedElsewhere(repository))

        moved.deleteIfExists()

        assertEquals(emptySet(), registry.recordedElsewhere(repository))
    }

    @Test
    fun `names recorded by a repository whose parent folder is gone too are still recorded elsewhere`() {
        val volume = home.resolve("volume").also { it.createDirectories() }
        val unmounted = volume.resolve("main-repo").also { it.createDirectories() }
        registry.record(unmounted.toString(), ComposeRegistryEntry("main-repo-task-9", "$unmounted-worktrees/TASK-9"))

        unmounted.deleteIfExists()
        volume.deleteIfExists()

        assertEquals(setOf("main-repo-task-9"), registry.recordedElsewhere(repository))
    }

    @Test
    fun `names recorded by a repository whose folder can't be reached are still recorded elsewhere`() {
        assumeTrue(home.fileSystem.supportedFileAttributeViews().contains("posix"))
        val locked = home.resolve("locked").also { it.createDirectories() }
        val hidden = locked.resolve("main-repo").also { it.createDirectories() }
        registry.record(hidden.toString(), ComposeRegistryEntry("main-repo-task-9", "$hidden-worktrees/TASK-9"))
        Files.setPosixFilePermissions(locked, emptySet())
        assumeTrue(!hidden.exists())

        val elsewhere = runCatching { registry.recordedElsewhere(repository) }
        Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("rwx------"))

        assertEquals(setOf("main-repo-task-9"), elsewhere.getOrThrow())
    }

    @Test
    fun `dropping nothing or from an unknown repository writes nothing`() {
        registry.drop(repository, emptySet())
        registry.drop(sibling, setOf("main-repo-task-9"))

        assertFalse(storage.exists())
    }

    @Test
    fun `a blank or unreadable file reads as empty and a missing repository keeps its path`() {
        storage.parent.createDirectories()
        storage.writeText(" ")
        assertEquals(emptyList(), registry.entries(repository))

        storage.deleteIfExists()
        storage.createDirectories()
        assertEquals(emptyList(), registry.entries(repository))
        assertEquals(emptyList(), registry.entries("${home}/gone"))
    }

    @Test
    fun `a failed write leaves no temporary file behind`() {
        blockWithNonEmptyFolder(storage)

        assertFails { registry.record(repository, task9) }

        assertEquals(emptyList(), temporaryFilesIn(storage.parent))
    }
}
