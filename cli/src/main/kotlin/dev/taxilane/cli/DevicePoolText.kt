package dev.taxilane.cli

import dev.taxilane.domain.model.PoolRelease

internal fun releasedName(release: PoolRelease): String = release.holderName.ifEmpty { "another worktree" }

internal fun limitText(limit: Int?): String = if (limit == null) "no limit" else limit.toString()
