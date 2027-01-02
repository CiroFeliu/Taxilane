package dev.taxilane.contract

import dev.taxilane.domain.io.ComposeProjectRegistry
import dev.taxilane.infrastructure.JsonComposeProjectRegistry
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories

class JsonComposeProjectRegistryContractTest : ComposeProjectRegistryContract() {

    private val home: Path = Files.createTempDirectory("compose-registry-contract")

    override val registry: ComposeProjectRegistry = JsonComposeProjectRegistry(home.resolve(".taxilane").resolve("compose-projects.json"))

    override fun repository(name: String): String = home.resolve(name).createDirectories().toString()
}
