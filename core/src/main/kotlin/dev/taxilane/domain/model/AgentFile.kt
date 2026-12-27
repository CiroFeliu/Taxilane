package dev.taxilane.domain.model

sealed interface AgentFile {
    val path: String
}

data class UserFile(override val path: String) : AgentFile

data class RepositoryFile(override val path: String, val workingTree: String) : AgentFile
