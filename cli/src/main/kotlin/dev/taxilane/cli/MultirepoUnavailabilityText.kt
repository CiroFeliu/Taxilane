package dev.taxilane.cli

import dev.taxilane.domain.model.MultirepoUnavailability
import dev.taxilane.domain.model.printable

internal val MultirepoUnavailability.label: String
    get() = when (this) {
        MultirepoUnavailability.FolderUnreachable -> "folder-unreachable"
        MultirepoUnavailability.DeclarationMissing -> "declaration-missing"
        is MultirepoUnavailability.InvalidDeclaration -> "invalid-declaration"
        is MultirepoUnavailability.ReadFailed -> "read-failed"
    }

internal val MultirepoUnavailability.detail: String?
    get() = when (this) {
        MultirepoUnavailability.FolderUnreachable, MultirepoUnavailability.DeclarationMissing -> null
        is MultirepoUnavailability.InvalidDeclaration -> detail
        is MultirepoUnavailability.ReadFailed -> detail
    }

internal val MultirepoUnavailability.explanation: String
    get() = when (this) {
        MultirepoUnavailability.FolderUnreachable -> "its folder can't be reached"
        MultirepoUnavailability.DeclarationMissing -> "its folder has no declaration"
        is MultirepoUnavailability.InvalidDeclaration -> "its declaration is invalid" + printableSuffix(detail)
        is MultirepoUnavailability.ReadFailed -> "its declaration couldn't be read" + printableSuffix(detail)
    }

private fun printableSuffix(detail: String): String = if (detail.isBlank()) "" else ": ${printable(detail)}"
