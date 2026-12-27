package dev.taxilane.ui.worktree

import dev.taxilane.domain.model.OverlapWorktree
import dev.taxilane.domain.model.Worktree

internal fun folderName(path: String): String = path.replace('\\', '/').trimEnd('/').substringAfterLast('/')

internal fun Worktree.displayName(): String = branch ?: folderName(path)

internal fun otherWorktreeName(worktree: OverlapWorktree): String = worktree.branch ?: folderName(worktree.path)
