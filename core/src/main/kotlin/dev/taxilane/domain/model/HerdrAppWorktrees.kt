package dev.taxilane.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class HerdrAppCheckout(val path: String, val branch: String?, val repository: String?)

@Serializable
data class TaxilaneRemoval(val path: String, val atMillis: Long)

@Serializable
data class HerdrAppWorktrees(
    val folder: String?,
    val checkouts: List<HerdrAppCheckout>,
    val pending: List<String>,
    val removedByTaxilane: List<TaxilaneRemoval>,
) {
    companion object {
        val EMPTY = HerdrAppWorktrees(folder = null, checkouts = emptyList(), pending = emptyList(), removedByTaxilane = emptyList())
    }
}
