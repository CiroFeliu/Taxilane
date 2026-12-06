package dev.taxilane.infrastructure

import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.channels.ServerSocketChannel
import java.nio.file.Files
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HerdrAppProcessesTest {

    private val folder = Files.createDirectories(createTempDirectory("hc").resolve("s"))

    @Test
    fun `a listening socket accepts and a missing or dead one doesn't`() {
        val path = folder.resolve("s.sock")
        ServerSocketChannel.open(StandardProtocolFamily.UNIX).use { server ->
            server.bind(UnixDomainSocketAddress.of(path))
            assertTrue(unixSocketAccepts(path.toString()))
        }
        assertFalse(unixSocketAccepts(folder.resolve("missing.sock").toString()))
        val stale = Files.writeString(folder.resolve("stale.sock"), "")
        assertFalse(unixSocketAccepts(stale.toString()))
    }

    @Test
    fun `a detached process starts without waiting for it`() {
        launchDetachedProcess(listOf("true"))
    }
}
