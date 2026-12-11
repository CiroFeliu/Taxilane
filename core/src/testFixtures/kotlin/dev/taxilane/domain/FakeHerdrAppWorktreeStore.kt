package dev.taxilane.domain

import dev.taxilane.domain.io.HerdrAppWorktreeStore
import dev.taxilane.domain.model.HerdrAppWorktrees

class FakeHerdrAppWorktreeStore(var state: HerdrAppWorktrees = HerdrAppWorktrees.EMPTY) : HerdrAppWorktreeStore {

    override fun read(): HerdrAppWorktrees = state

    override fun update(transform: (HerdrAppWorktrees) -> HerdrAppWorktrees) {
        state = transform(state)
    }
}
