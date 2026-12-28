package dev.taxilane.domain.model

const val ORCA_START_SECONDS = 30

const val ORCA_MINIMUM_VERSION = "1.4.243"

const val ORCA_KEEPS_SIMULATOR_VERSION = "1.4.305"

data class OrcaStatus(val running: Boolean, val version: String? = null) {
    val keepsReplacedSimulator: Boolean get() = version != null && !isOlderOrcaVersion(version, ORCA_KEEPS_SIMULATOR_VERSION)
}

fun isOlderOrcaVersion(version: String, minimum: String): Boolean {
    val parts = version.split('.', '-').map { it.toIntOrNull() ?: 0 }
    val required = minimum.split('.').map { it.toInt() }
    for (index in required.indices) {
        val part = parts.getOrNull(index) ?: 0
        if (part != required[index]) return part < required[index]
    }
    return false
}

data class OrcaRepo(val id: String, val path: String, val externalWorktreeVisibility: String? = null)

data class OrcaAgent(
    val agent: String,
    val state: AgentState?,
    val activity: AgentActivity? = null,
    val paneKey: String? = null,
    val stateStartedAt: Long? = null,
)

data class OrcaPort(val port: Int, val worktreePath: String, val process: String? = null, val url: String? = null)

data class OrcaWorktree(
    val path: String,
    val createdByOrca: Boolean,
    val agents: List<OrcaAgent> = emptyList(),
    val folderId: String? = null,
    val comment: String? = null,
    val workspaceStatus: String? = null,
    val linkedPullRequest: Int? = null,
    val linkedIssue: Int? = null,
) {
    val workspace: OrcaWorkspace get() = folderId?.let(OrcaWorkspace::Folder) ?: OrcaWorkspace.Worktree(path)
}

sealed interface OrcaWorkspace {
    val selector: String

    data class Worktree(val path: String) : OrcaWorkspace {
        override val selector: String get() = "path:$path"
    }

    data class Folder(val id: String) : OrcaWorkspace {
        override val selector: String get() = "id:folder:$id"
    }
}

data class OrcaWorktreeUpdate(
    val comment: String? = null,
    val workspaceStatus: String? = null,
    val pullRequest: Int? = null,
    val issue: Int? = null,
) {
    val isEmpty: Boolean get() = comment == null && workspaceStatus == null && pullRequest == null && issue == null
}

data class OrcaTerminal(val handle: String, val worktreePath: String, val title: String? = null, val paneKey: String? = null)

enum class OrcaOutcome { STARTED_AGENT, FOCUSED, ALREADY_OPEN }

data class OrcaOpening(
    val outcome: OrcaOutcome,
    val terminalHandle: String,
    val agent: String?,
    val sessionName: String? = null,
    val emulator: String? = null,
    val simulator: String? = null,
    val devicesSkipped: Boolean = false,
    val physicalDevice: String? = null,
)

sealed interface OrcaEmulatorView {
    data object Shown : OrcaEmulatorView

    data object NotOpen : OrcaEmulatorView

    data object Skipped : OrcaEmulatorView

    data object Unsupported : OrcaEmulatorView

    data object NoTerminals : OrcaEmulatorView

    data class Failed(val message: String) : OrcaEmulatorView
}
