package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.worktreeFolderName

fun resolveWorktreeTarget(
    target: String,
    worktrees: List<Worktree>,
    config: ProjectConfig,
    canonicalPath: (String) -> String,
): Worktree {
    val resolved = findWorktreeTarget(target, worktrees, config, canonicalPath)
    if (resolved.isMain) throw WorktreeError.CannotRemoveMainWorktree(resolved.path)
    return resolved
}

fun findWorktreeTarget(
    target: String,
    worktrees: List<Worktree>,
    config: ProjectConfig,
    canonicalPath: (String) -> String,
): Worktree = byPath(target, worktrees, canonicalPath)
    ?: unique(target, worktrees.filter { it.branch == target })
    ?: byTaskId(target, worktrees, config, canonicalPath)
    ?: throw WorktreeError.WorktreeTargetNotFound(target)

private fun byPath(target: String, worktrees: List<Worktree>, canonicalPath: (String) -> String): Worktree? =
    worktrees.firstOrNull { canonicalPath(it.path) == canonicalPath(target) }

private fun byTaskId(
    target: String,
    worktrees: List<Worktree>,
    config: ProjectConfig,
    canonicalPath: (String) -> String,
): Worktree? {
    if (target.isBlank()) return null
    val linked = worktrees.filter { !it.isMain }
    val named = linked.filter { folderName(it.path) == worktreeFolderName(normalizeTaskId(target)) }
    return inWorktreesFolder(target, linked, config, canonicalPath)
        ?: unique(target, named.filter { !it.isPrunable })
        ?: unique(target, named)
}

private fun inWorktreesFolder(
    target: String,
    linked: List<Worktree>,
    config: ProjectConfig,
    canonicalPath: (String) -> String,
): Worktree? {
    if (config.worktreesRoot.isBlank()) return null
    val folder = canonicalPath(config.worktreePathFor(normalizeTaskId(target)))
    return unique(target, linked.filter { canonicalPath(it.path) == folder })
}

private fun folderName(path: String): String = path.replace('\\', '/').trimEnd('/').substringAfterLast('/')

private fun unique(target: String, matches: List<Worktree>): Worktree? = when (matches.size) {
    0 -> null
    1 -> matches.single()
    else -> throw WorktreeError.AmbiguousWorktreeTarget(target, matches.map { it.path })
}
