package dev.taxilane.domain.model

internal fun hasCheckoutBetween(directory: String, isRoot: (String) -> Boolean, hasGitEntry: (String) -> Boolean): Boolean =
    generateSequence(normalizePath(directory)) { folder -> folder.substringBeforeLast('/', "").ifEmpty { null } }
        .takeWhile { !isRoot(it) }
        .any(hasGitEntry)
