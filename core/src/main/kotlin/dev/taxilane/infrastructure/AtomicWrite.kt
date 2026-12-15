package dev.taxilane.infrastructure

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermissions

internal fun writeAtomically(target: Path, text: String, privateFile: Boolean = false, createParent: Boolean = true) =
    writeAtomically(target, privateFile, createParent) { Files.writeString(it, if (text.endsWith("\n")) text else text + "\n") }

internal fun writeAtomically(target: Path, privateFile: Boolean = false, createParent: Boolean = true, write: (Path) -> Unit) {
    val folder = target.toAbsolutePath().parent
    if (createParent) Files.createDirectories(folder)
    val tempFile = Files.createTempFile(folder, ".${target.fileName}", ".tmp")
    var moved = false
    try {
        if (privateFile) { val _ = runCatching { Files.setPosixFilePermissions(tempFile, PosixFilePermissions.fromString("rw-------")) } }
        write(tempFile)
        Files.move(tempFile, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        moved = true
    } finally {
        if (!moved) { val _ = runCatching { Files.deleteIfExists(tempFile) } }
    }
}

internal fun moveAtomically(from: Path, to: Path) {
    Files.move(from, to, StandardCopyOption.ATOMIC_MOVE)
}
