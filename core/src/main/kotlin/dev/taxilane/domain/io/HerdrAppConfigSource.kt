package dev.taxilane.domain.io

interface HerdrAppConfigSource {

    fun worktreesRoot(): String?

    companion object {
        val NONE: HerdrAppConfigSource = object : HerdrAppConfigSource {
            override fun worktreesRoot(): String? = null
        }
    }
}
