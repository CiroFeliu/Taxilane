package dev.taxilane.domain.io

interface HerdrConfigSource {

    fun configPath(): String

    fun worktreesRoot(): String
}
