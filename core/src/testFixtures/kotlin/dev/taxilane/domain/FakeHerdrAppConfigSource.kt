package dev.taxilane.domain

import dev.taxilane.domain.io.HerdrAppConfigSource

class FakeHerdrAppConfigSource(var root: String? = "/home/dev/.herdr/worktrees") : HerdrAppConfigSource {

    override fun worktreesRoot(): String? = root
}
