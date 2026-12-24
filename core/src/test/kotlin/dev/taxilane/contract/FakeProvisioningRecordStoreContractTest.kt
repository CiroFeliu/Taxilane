package dev.taxilane.contract

import dev.taxilane.domain.FakeProvisioningRecordStore
import dev.taxilane.domain.io.ProvisioningRecordStore

class FakeProvisioningRecordStoreContractTest : ProvisioningRecordStoreContract() {

    override val store: ProvisioningRecordStore = FakeProvisioningRecordStore(withoutAdminFolder = setOf(folder("plain")), liveness = liveness)

    override fun linkedWorktree(name: String): String = folder(name)

    override fun folderWithoutAdminFolder(name: String): String = folder(name)

    private fun folder(name: String) = "/contract/$name"
}
