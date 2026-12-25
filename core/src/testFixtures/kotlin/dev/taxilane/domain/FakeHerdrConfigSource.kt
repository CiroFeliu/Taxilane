package dev.taxilane.domain

import dev.taxilane.domain.io.HerdrConfigSource

class FakeHerdrConfigSource(
    private val root: String = "/home/dev/.herdr/worktrees",
    private val config: String = "/home/dev/.config/herdr/config.toml",
) : HerdrConfigSource {

    override fun configPath(): String = config

    override fun worktreesRoot(): String = root
}
