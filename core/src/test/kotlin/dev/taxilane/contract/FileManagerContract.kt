package dev.taxilane.contract

import dev.taxilane.domain.io.DirectoryListing
import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.SymbolicLinksNotSupported
import dev.taxilane.domain.model.UnavailableReason
import java.io.IOException
import org.junit.Assume.assumeTrue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

abstract class FileManagerContract {

    abstract val files: FileManager
    abstract val root: String

    abstract fun createDirectory(path: String)

    abstract fun makeReadOnly(path: String)

    private fun at(relative: String): String = "$root/$relative"

    private fun relative(path: String): String = path.replace('\\', '/').removePrefix(root.replace('\\', '/')).removePrefix("/")

    private fun link(target: String, link: String) {
        try {
            files.createSymbolicLink(target, link)
        } catch (_: SymbolicLinksNotSupported) {
            assumeTrue("symbolic links are not supported here", false)
        }
    }

    private fun sorted(listing: DirectoryListing): DirectoryListing =
        DirectoryListing(listing.files.sorted(), listing.skippedLinks.sorted(), listing.unreadable.sorted())

    @Test
    fun `a written file can be read back and exists, creating its missing parents`() {
        files.writeText(at("a/b/c.txt"), "hello")
        assertEquals("hello", files.readText(at("a/b/c.txt")))
        assertTrue(files.exists(at("a/b/c.txt")))
        assertTrue(files.isDirectory(at("a/b")))
        assertFalse(files.isDirectory(at("a/b/c.txt")))
        assertNull(files.unavailableReason(at("a/b/c.txt")))
    }

    @Test
    fun `each temporary directory is new, empty and can be deleted with its content`() {
        val first = files.createTemporaryDirectory("contract")
        val second = files.createTemporaryDirectory("contract")
        try {
            assertNotEquals(first, second)
            assertEquals(emptyList(), files.listNames(first))
            files.writeText("$first/nested/file.txt", "content")
        } finally {
            files.deleteRecursively(first)
            files.deleteRecursively(second)
        }
        assertFalse(files.exists(first))
        assertFalse(files.exists(second))
    }

    @Test
    fun `writing over a file replaces its content`() {
        files.writeText(at("f.txt"), "first")
        files.writeText(at("f.txt"), "second")
        assertEquals("second", files.readText(at("f.txt")))
    }

    @Test
    fun `writing through a symlink updates the target and keeps the link`() {
        files.writeText(at("dotfiles/config.toml"), "first")
        link(at("dotfiles/config.toml"), at("app/config.toml"))
        files.writeTextThroughLink(at("app/config.toml"), "second")
        assertTrue(files.isSymbolicLinkTo(at("app/config.toml"), at("dotfiles/config.toml")))
        assertEquals("second", files.readText(at("dotfiles/config.toml")))
        assertEquals(listOf("config.toml"), files.listNames(at("dotfiles")))
        assertEquals(listOf("config.toml"), files.listNames(at("app")))
    }

    @Test
    fun `writing through a broken symlink leaves a file and doesn't create the target`() {
        createDirectory(at("elsewhere"))
        link(at("elsewhere/gone.txt"), at("link.txt"))
        files.writeTextThroughLink(at("link.txt"), "text")
        assertFalse(files.isSymbolicLink(at("link.txt")))
        assertEquals("text", files.readText(at("link.txt")))
        assertFalse(files.exists(at("elsewhere/gone.txt")))
    }

    @Test
    fun `a plain write over a symlink replaces the link and keeps the target`() {
        files.writeText(at("target.txt"), "first")
        link(at("target.txt"), at("link.txt"))
        files.writeText(at("link.txt"), "second")
        assertFalse(files.isSymbolicLink(at("link.txt")))
        assertEquals("second", files.readText(at("link.txt")))
        assertEquals("first", files.readText(at("target.txt")))
    }

    @Test
    fun `a link to a read-only file can't be written through and keeps its target`() {
        files.writeText(at("store/config.toml"), "first")
        link(at("store/config.toml"), at("app/config.toml"))
        val writable = files.canWriteThroughLink(at("app/config.toml"))
        makeReadOnly(at("store/config.toml"))
        assertTrue(writable)
        assertFalse(files.canWriteThroughLink(at("app/config.toml")))
        assertFailsWith<IOException> { files.writeTextThroughLink(at("app/config.toml"), "second") }
        assertEquals("first", files.readText(at("store/config.toml")))
    }

    @Test
    fun `a missing file under a writable folder can be written`() {
        assertTrue(files.canWriteThroughLink(at("new/folder/file.txt")))
    }

    @Test
    fun `a missing file can't be written under a file or a broken folder link`() {
        files.writeText(at("file"), "text")
        assertFalse(files.canWriteThroughLink(at("file/folder/config.toml")))
        link(at("gone"), at("folder"))
        assertFalse(files.canWriteThroughLink(at("folder/config.toml")))
        assertFailsWith<IOException> { files.writeTextThroughLink(at("folder/config.toml"), "text") }
    }

    @Test
    fun `writing through a path that isn't a link writes the file`() {
        files.writeTextThroughLink(at("new/file.txt"), "first")
        files.writeTextThroughLink(at("new/file.txt"), "second")
        assertEquals("second", files.readText(at("new/file.txt")))
    }

    @Test
    fun `a missing path doesn't exist and reads as nothing`() {
        assertFalse(files.exists(at("missing")))
        assertNull(files.readText(at("missing")))
        assertNull(files.lastModifiedMillis(at("missing")))
        assertNull(files.listNames(at("missing")))
        assertEquals(emptyMap(), files.readProperties(at("missing")))
        assertEquals(UnavailableReason.Missing, files.unavailableReason(at("missing")))
        assertEquals(emptyList(), files.modificationStamps(at("missing")))
    }

    @Test
    fun `a copy keeps the content and both files exist`() {
        files.writeText(at("source.txt"), "secret=1")
        files.copy(at("source.txt"), at("nested/copy.txt"))
        assertEquals("secret=1", files.readText(at("nested/copy.txt")))
        assertTrue(files.exists(at("source.txt")))
        assertTrue(files.hasSameContent(at("source.txt"), at("nested/copy.txt")))
    }

    @Test
    fun `different or missing files don't have the same content`() {
        files.writeText(at("a.txt"), "a")
        files.writeText(at("b.txt"), "b")
        assertFalse(files.hasSameContent(at("a.txt"), at("b.txt")))
        assertFalse(files.hasSameContent(at("a.txt"), at("missing.txt")))
    }

    @Test
    fun `paths under the root are inside it, and paths that climb out are not`() {
        createDirectory(at("work"))
        createDirectory(at("other"))
        assertTrue(files.isInside(at("work"), at("work/new/file.txt")))
        assertTrue(files.isInside(at("work"), at("work")))
        assertFalse(files.isInside(at("work"), at("work/../other/file.txt")))
        assertFalse(files.isInside(at("work"), at("other")))
        assertFalse(files.isInside(at("missing-root"), at("missing-root/file.txt")))
    }

    @Test
    fun `a link inside the root that points outside is not inside`() {
        createDirectory(at("work"))
        files.writeText(at("outside/secret.txt"), "s")
        link(at("outside"), at("work/escape"))
        assertFalse(files.isInside(at("work"), at("work/escape/secret.txt")))
    }

    @Test
    fun `a broken link or a loop inside the root is not inside`() {
        createDirectory(at("work"))
        link(at("work/gone.txt"), at("work/broken.txt"))
        link(at("work/loop.txt"), at("work/loop.txt"))
        assertFalse(files.isInside(at("work"), at("work/broken.txt")))
        assertFalse(files.isInside(at("work"), at("work/loop.txt")))
    }

    @Test
    fun `a chain is inside the root only when it ends inside`() {
        files.writeText(at("outside/file.txt"), "o")
        files.writeText(at("work/file.txt"), "i")
        link(at("outside/file.txt"), at("work/leaving.txt"))
        link(at("work/leaving.txt"), at("work/first.txt"))
        link(at("work/file.txt"), at("work/staying.txt"))
        link(at("work/staying.txt"), at("work/second.txt"))
        assertFalse(files.isInside(at("work"), at("work/first.txt")))
        assertTrue(files.isInside(at("work"), at("work/second.txt")))
    }

    @Test
    fun `writing through a chain updates its last target and keeps every link`() {
        files.writeText(at("dotfiles/settings.json"), "first")
        link(at("dotfiles/settings.json"), at("middle.json"))
        link(at("middle.json"), at("app/settings.json"))
        files.writeTextThroughLink(at("app/settings.json"), "second")
        assertEquals("second", files.readText(at("dotfiles/settings.json")))
        assertTrue(files.isSymbolicLink(at("middle.json")))
        assertTrue(files.isSymbolicLink(at("app/settings.json")))
    }

    @Test
    fun `the real path is the end of the links, also those of its folders`() {
        files.writeText(at("dotfiles/settings.json"), "s")
        link(at("dotfiles/settings.json"), at("middle.json"))
        link(at("middle.json"), at("first.json"))
        link(at("dotfiles"), at("app"))
        assertEquals("dotfiles/settings.json", files.realPath(at("first.json"))?.let(::relative))
        assertEquals("dotfiles/settings.json", files.realPath(at("app/settings.json"))?.let(::relative))
        assertEquals("dotfiles/settings.json", files.realPath(at("dotfiles/settings.json"))?.let(::relative))
    }

    @Test
    fun `a missing file, a broken link and a loop have no real path`() {
        createDirectory(at("work"))
        link(at("gone.txt"), at("work/broken.txt"))
        link(at("work/loop.txt"), at("work/loop.txt"))
        assertNull(files.realPath(at("missing.txt")))
        assertNull(files.realPath(at("work/broken.txt")))
        assertNull(files.realPath(at("work/loop.txt")))
    }

    @Test
    fun `a folder lists its files and skips its links`() {
        files.writeText(at("tree/a.txt"), "a")
        files.writeText(at("tree/sub/b.txt"), "b")
        files.writeText(at("target.txt"), "t")
        link(at("target.txt"), at("tree/link.txt"))
        assertEquals(DirectoryListing(listOf("a.txt", "sub/b.txt"), listOf("link.txt")), sorted(files.listTree(at("tree"))))
        assertEquals(listOf("a.txt", "link.txt", "sub"), files.listNames(at("tree")))
    }

    @Test
    fun `a file or a missing path lists nothing`() {
        files.writeText(at("file.txt"), "x")
        assertEquals(DirectoryListing(), files.listTree(at("file.txt")))
        assertEquals(DirectoryListing(), files.listTree(at("missing")))
        assertNull(files.listNames(at("file.txt")))
    }

    @Test
    fun `a folder deleted recursively leaves nothing behind`() {
        files.writeText(at("gone/a.txt"), "a")
        files.writeText(at("gone/sub/b.txt"), "b")
        files.writeText(at("kept.txt"), "k")
        files.deleteRecursively(at("gone"))
        assertFalse(files.exists(at("gone")))
        assertFalse(files.exists(at("gone/sub/b.txt")))
        assertNull(files.readText(at("gone/a.txt")))
        assertNull(files.listNames(at("gone")))
        assertTrue(files.exists(at("kept.txt")))
        files.deleteRecursively(at("never-there"))
    }

    @Test
    fun `deleting a recursively linked folder removes the link and keeps the target`() {
        files.writeText(at("real/a.txt"), "a")
        link(at("real"), at("alias"))
        files.deleteRecursively(at("alias"))
        assertFalse(files.isSymbolicLink(at("alias")))
        assertEquals("a", files.readText(at("real/a.txt")))
    }

    @Test
    fun `a link reads through to its target and knows what it points to`() {
        files.writeText(at("target.txt"), "through")
        files.writeText(at("other.txt"), "other")
        link(at("target.txt"), at("links/link.txt"))
        assertTrue(files.isSymbolicLink(at("links/link.txt")))
        assertFalse(files.isSymbolicLink(at("target.txt")))
        assertTrue(files.isSymbolicLinkTo(at("links/link.txt"), at("target.txt")))
        assertFalse(files.isSymbolicLinkTo(at("links/link.txt"), at("other.txt")))
        assertFalse(files.isSymbolicLinkTo(at("target.txt"), at("target.txt")))
        assertEquals("through", files.readText(at("links/link.txt")))
    }

    @Test
    fun `a link replaces the previous one`() {
        files.writeText(at("first.txt"), "1")
        files.writeText(at("second.txt"), "2")
        link(at("first.txt"), at("link.txt"))
        link(at("second.txt"), at("link.txt"))
        assertEquals("2", files.readText(at("link.txt")))
    }

    @Test
    fun `a link whose target is gone is broken`() {
        files.writeText(at("target.txt"), "t")
        link(at("target.txt"), at("link.txt"))
        files.deleteFile(at("target.txt"))
        assertFalse(files.exists(at("link.txt")))
        assertTrue(files.isSymbolicLink(at("link.txt")))
        assertTrue(files.unavailableReason(at("link.txt")) is UnavailableReason.BrokenLink)
    }

    @Test
    fun `deleting a link keeps its target, and deleting a missing file does nothing`() {
        files.writeText(at("target.txt"), "t")
        link(at("target.txt"), at("link.txt"))
        files.deleteFile(at("link.txt"))
        assertFalse(files.isSymbolicLink(at("link.txt")))
        assertEquals("t", files.readText(at("target.txt")))
        files.deleteFile(at("missing.txt"))
    }

    @Test
    fun `properties are read from a properties file`() {
        files.writeText(at("local.properties"), "sdk.dir=/opt/sdk\nname = two words\n")
        assertEquals(mapOf("sdk.dir" to "/opt/sdk", "name" to "two words"), files.readProperties(at("local.properties")))
    }

    @Test
    fun `modification stamps cover a folder and everything in it`() {
        files.writeText(at("stamped/a.txt"), "a")
        files.writeText(at("stamped/sub/b.txt"), "b")
        val stamped = files.modificationStamps(at("stamped")).map { relative(it.first) }.sorted()
        assertEquals(listOf("stamped", "stamped/a.txt", "stamped/sub", "stamped/sub/b.txt"), stamped)
        assertNotNull(files.lastModifiedMillis(at("stamped/a.txt")))
    }

    @Test
    fun `a file's modification time can be set back`() {
        files.writeText(at("dated.txt"), "x")

        files.setLastModifiedMillis(at("dated.txt"), 1_700_000_000_000)

        assertEquals(1_700_000_000_000, files.lastModifiedMillis(at("dated.txt")))
        assertEquals("x", files.readText(at("dated.txt")))
    }

    @Test
    fun `a folder's size adds up its files and leaves the excluded folders out`() {
        files.writeText(at("sized/a.txt"), "12345")
        files.writeText(at("sized/sub/b.txt"), "123")
        files.writeText(at("sized/cache/c.txt"), "1234567")
        assertEquals(15, files.directorySize(at("sized")))
        assertEquals(8, files.directorySize(at("sized"), setOf(at("sized/cache"))))
    }

    @Test
    fun `a linked folder is not walked for stamps or size`() {
        files.writeText(at("real/a.txt"), "12345")
        link(at("real"), at("alias"))
        assertEquals(listOf("alias"), files.modificationStamps(at("alias")).map { relative(it.first) })
        assertEquals(0, files.directorySize(at("alias")))
    }
}
