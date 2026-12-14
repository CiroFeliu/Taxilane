package dev.taxilane.contract

import dev.taxilane.domain.io.FileManager
import dev.taxilane.infrastructure.NioFileManager
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.io.path.ExperimentalPathApi
import kotlin.test.AfterTest

class NioFileManagerContractTest : FileManagerContract() {

    private val folder: Path = createTempDirectory("file-manager-contract").toRealPath()

    override val files: FileManager = NioFileManager()
    override val root: String = folder.toString()

    override fun createDirectory(path: String) {
        Files.createDirectories(Path.of(path))
    }

    @OptIn(ExperimentalPathApi::class)
    @AfterTest
    fun deleteFolder() {
        folder.deleteRecursively()
    }
}
