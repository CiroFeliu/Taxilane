package dev.taxilane.contract

import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.io.FileManager

class InMemoryFileManagerContractTest : FileManagerContract() {

    private val memory = InMemoryFileManager()

    override val files: FileManager = memory
    override val root: String = "/contract"

    override fun createDirectory(path: String) = memory.createDirectory(path)

    override fun makeReadOnly(path: String) {
        memory.readOnly += path
    }
}
