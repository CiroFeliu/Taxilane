package dev.taxilane.domain.model

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.Test
import kotlin.test.assertEquals

class CanonicalDirectoryTest {

    @Test
    fun `a directory resolves to its real path and a missing one stays as given`() {
        val folder = Files.createTempDirectory("canonical")
        try {
            assertEquals(normalizePath(folder.toRealPath().toString()), canonicalDirectory("$folder/."))
            assertEquals("/projects/missing", canonicalDirectory("/projects/missing"))
        } finally {
            Files.delete(folder)
        }
    }

    @Test
    fun `a path that no longer exists resolves through its deepest existing folder`() {
        val folder = Files.createTempDirectory("canonical")
        try {
            val real = Files.createDirectory(folder.resolve("real")).toRealPath()
            val link = Files.createSymbolicLink(folder.resolve("link"), real)
            val expected = normalizePath(real.resolve("repo/branch").toString())

            assertEquals(expected, canonicalPath("$link/repo/branch/"))
            assertEquals(normalizePath(real.toString()), canonicalPath(link.toString()))
            assertEquals(canonicalKey("$link/repo/branch"), canonicalKey("$real/repo/./branch"))
            assertTrue(canonicalKey("$link/repo/branch") != canonicalKey("$real/repo/other"))
            assertEquals("bad\u0000path", canonicalPath("bad\u0000path"))
            assertEquals(normalizePath(Path.of("missing").toAbsolutePath().toRealPathOfParent()), canonicalPath("missing"))
        } finally {
            folder.toFile().deleteRecursively()
        }
    }

    private fun Path.toRealPathOfParent(): String = parent.toRealPath().resolve(fileName).toString()

    @Test
    fun `paths compare without case only where the file system ignores it`() {
        assertEquals("/projects/task-1", caseKey("/Projects/TASK-1", caseInsensitive = true))
        assertEquals("/Projects/TASK-1", caseKey("/Projects/TASK-1", caseInsensitive = false))
    }

    @Test
    fun `only macOS and Windows file systems ignore case`() {
        assertTrue(isCaseInsensitiveFileSystem("Mac OS X"))
        assertTrue(isCaseInsensitiveFileSystem("Windows 11"))
        assertFalse(isCaseInsensitiveFileSystem("Linux"))
    }
}
