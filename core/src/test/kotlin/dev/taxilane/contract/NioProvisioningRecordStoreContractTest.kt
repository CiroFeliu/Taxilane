package dev.taxilane.contract

import dev.taxilane.domain.io.ProvisioningRecordStore
import dev.taxilane.infrastructure.NioProvisioningRecordStore
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createDirectories
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.io.path.writeText
import kotlin.test.AfterTest

class NioProvisioningRecordStoreContractTest : ProvisioningRecordStoreContract() {

    private val root: Path = createTempDirectory("provisioning-record-contract").toRealPath()

    override val store: ProvisioningRecordStore = NioProvisioningRecordStore(liveness)

    override fun linkedWorktree(name: String): String {
        val admin = root.resolve("main-repo/.git/worktrees/$name").createDirectories()
        val worktree = root.resolve(name).createDirectories()
        worktree.resolve(".git").writeText("gitdir: $admin\n")
        return worktree.toString()
    }

    override fun folderWithoutAdminFolder(name: String): String = root.resolve(name).createDirectories().toString()

    @OptIn(ExperimentalPathApi::class)
    @AfterTest
    fun deleteFolder() {
        root.deleteRecursively()
    }
}
