package dev.taxilane.contract

import dev.taxilane.domain.io.FileManager
import dev.taxilane.infrastructure.NioFileManager
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assume.assumeTrue
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest

class NioFileManagerContractTest : FileManagerContract() {

    private val folder: Path = createTempDirectory("file-manager-contract").toRealPath()

    override val files: FileManager = NioFileManager()
    override val root: String = folder.toString()

    override fun createDirectory(path: String) {
        Files.createDirectories(Path.of(path))
    }

    override fun makeReadOnly(path: String) {
        val file = File(path)
        assumeTrue(file.setWritable(false) && !file.canWrite())
    }

    @AfterTest
    fun deleteFolder() {
        files.deleteRecursively(root)
    }
}
