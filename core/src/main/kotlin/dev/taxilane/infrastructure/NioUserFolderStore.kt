package dev.taxilane.infrastructure

import dev.taxilane.domain.io.UserFolderStore
import java.nio.file.Path
import kotlin.io.path.exists

class NioUserFolderStore : UserFolderStore {
    override fun exists(path: String): Boolean = Path.of(path).exists()

    override fun isLocked(lockFile: String): Boolean {
        val path = Path.of(lockFile)
        return path.exists() && FileAppInstanceLock(path).isHeldByAnyInstance()
    }

    override fun move(from: String, to: String) {
        moveAtomically(Path.of(from), Path.of(to))
    }
}
