package dev.taxilane.infrastructure

import java.io.File
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.channels.SocketChannel

internal fun unixSocketAccepts(path: String): Boolean {
    if (!File(path).exists()) return false
    return try {
        SocketChannel.open(StandardProtocolFamily.UNIX).use { it.connect(UnixDomainSocketAddress.of(path)) }
    } catch (error: Exception) {
        false
    }
}

internal fun launchDetachedProcess(command: List<String>) {
    ProcessBuilder(WindowsArguments.prepare(command, System.getProperty("os.name")))
        .redirectErrorStream(true)
        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
        .redirectInput(ProcessBuilder.Redirect.from(nullDevice(File.separatorChar)))
        .start()
}
