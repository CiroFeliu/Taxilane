package dev.taxilane.contract

import dev.taxilane.domain.FakeAndroidSdk

class FakeAvdCopiesContractTest : AvdCopiesContract() {

    override val sdk = FakeAndroidSdk()

    override val worktreesFolder = "/contract/worktrees"

    override suspend fun copyWithoutRecord(base: String, repositoryPath: String, worktreePath: String): String =
        sdk.cloneAvd(base, repositoryPath, worktreePath).also { sdk.owners.remove(it) }
}
