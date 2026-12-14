package dev.taxilane.infrastructure

import java.io.IOException
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import kotlin.io.path.createDirectories
import kotlin.io.path.createTempDirectory
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class AtomicWriteTest {

    private val root = createTempDirectory("atomic-write-test")

    @AfterTest
    fun tearDown() {
        root.toFile().deleteRecursively()
    }

    @Test
    fun `replaces the file with the text ending in a newline, creating its folder`() {
        val target = root.resolve("nested").resolve("settings.json")

        writeAtomically(target, "{}")
        assertEquals("{}\n", target.readText())

        writeAtomically(target, "[]\n")
        assertEquals("[]\n", target.readText())
        assertEquals(listOf("settings.json"), target.parent.listDirectoryEntries().map { it.name })
    }

    @Test
    fun `a private file is readable and writable only by the user`() {
        val target = root.resolve("trust.json")

        writeAtomically(target, "{}", privateFile = true)

        val permissions = runCatching { Files.getPosixFilePermissions(target) }.getOrNull() ?: return
        assertEquals(PosixFilePermissions.fromString("rw-------"), permissions)
    }

    @Test
    fun `a failed move leaves no temporary file behind`() {
        val target = root.resolve("projects.json").also { it.createDirectories() }
        target.resolve("inside").writeText("blocks the replacement")

        assertFailsWith<IOException> { writeAtomically(target, "[]") }

        assertEquals(listOf("projects.json"), root.listDirectoryEntries().map { it.name })
    }

    @Test
    fun `the function form writes exactly what it is given, in a hidden temporary file`() {
        val target = root.resolve("badge.png")
        var temporaryName = ""

        writeAtomically(target) { temporary ->
            temporaryName = temporary.name
            temporary.writeText("verbatim")
        }

        assertEquals("verbatim", target.readText())
        assertTrue(temporaryName.startsWith(".badge.png") && temporaryName.endsWith(".tmp"))
        assertEquals(listOf("badge.png"), root.listDirectoryEntries().map { it.name })
    }

    @Test
    fun `a failure in the writing step that isn't an IOException leaves no temporary file and keeps the previous file`() {
        val target = root.resolve("badge.png").also { it.writeText("previous") }

        assertFailsWith<IllegalArgumentException> { writeAtomically(target) { throw IllegalArgumentException("no writer") } }

        assertEquals("previous", target.readText())
        assertEquals(listOf("badge.png"), root.listDirectoryEntries().map { it.name })
    }

    @Test
    fun `a folder moves in one step with its contents`() {
        val from = root.resolve(".shogunai").also { it.createDirectories() }
        from.resolve("projects.json").writeText("{}")

        moveAtomically(from, root.resolve(".taxilane"))

        assertEquals(listOf(".taxilane"), root.listDirectoryEntries().map { it.name })
        assertEquals("{}", root.resolve(".taxilane/projects.json").readText())
    }

    @Test
    fun `without creating the parent, a write into a missing folder fails and leaves it missing`() {
        val target = root.resolve("removed").resolve("taxilane-env.json")

        assertFailsWith<IOException> { writeAtomically(target, "{}", createParent = false) }

        assertEquals(emptyList(), root.listDirectoryEntries().map { it.name })
    }
}
