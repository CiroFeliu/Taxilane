package dev.taxilane.infrastructure

import dev.taxilane.domain.io.HerdrAppWorktreeStore
import dev.taxilane.domain.model.HerdrAppWorktrees
import kotlinx.serialization.json.Json
import java.nio.file.Path

class JsonHerdrAppWorktreeStore(path: Path) : HerdrAppWorktreeStore {

    private val file = VersionedJsonFile(path, HerdrAppWorktrees.serializer(), Json { prettyPrint = true }, HerdrAppWorktrees.EMPTY)

    override fun read(): HerdrAppWorktrees = runCatching { file.read() }.getOrDefault(HerdrAppWorktrees.EMPTY)

    override fun update(transform: (HerdrAppWorktrees) -> HerdrAppWorktrees) {
        file.update(transform)
    }
}
