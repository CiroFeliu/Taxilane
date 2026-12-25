package dev.taxilane.domain.usecase

internal data class SkippedConfiguration(
    val commands: List<List<String>> = emptyList(),
    val variables: List<String> = emptyList(),
)
