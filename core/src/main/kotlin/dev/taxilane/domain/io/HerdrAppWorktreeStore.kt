package dev.taxilane.domain.io

import dev.taxilane.domain.model.HerdrAppWorktrees

interface HerdrAppWorktreeStore {

    fun read(): HerdrAppWorktrees

    fun update(transform: (HerdrAppWorktrees) -> HerdrAppWorktrees)

    companion object {
        val NONE: HerdrAppWorktreeStore = object : HerdrAppWorktreeStore {
            override fun read(): HerdrAppWorktrees = HerdrAppWorktrees.EMPTY

            override fun update(transform: (HerdrAppWorktrees) -> HerdrAppWorktrees) = Unit
        }
    }
}
