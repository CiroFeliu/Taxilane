package dev.taxilane.contract

import dev.taxilane.domain.FakeComposeProjectRegistry
import dev.taxilane.domain.io.ComposeProjectRegistry

class FakeComposeProjectRegistryContractTest : ComposeProjectRegistryContract() {

    override val registry: ComposeProjectRegistry = FakeComposeProjectRegistry()

    override fun repository(name: String): String = "/contract/$name"
}
