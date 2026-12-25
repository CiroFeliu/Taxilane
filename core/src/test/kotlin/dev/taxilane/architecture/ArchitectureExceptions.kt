package dev.taxilane.architecture

private fun domain(path: String): String = "$DOMAIN_SOURCES/$path"

private fun core(path: String): String = "core/src/main/kotlin/dev/taxilane/$path"

private fun cli(path: String): String = "cli/src/main/kotlin/dev/taxilane/cli/$path"

private fun desktop(path: String): String = "desktopApp/src/main/kotlin/dev/taxilane/$path"

val DOMAIN_SYSTEM_ACCESS_EXCEPTIONS: Map<String, Set<String>> = mapOf(
    domain("model/Multirepo.kt") to setOf("java.nio.file"),
    domain("model/RepositoryConfigRules.kt") to setOf("java.nio.file"),
    domain("model/SameDirectory.kt") to setOf("java.nio.file", "System.getProperty"),
    domain("model/Tools.kt") to setOf("System.getProperty"),
    domain("model/Update.kt") to setOf("System.getProperty"),
    domain("usecase/CopyWorktreeLaunchCommandUseCase.kt") to setOf("System.getProperty"),
    domain("usecase/DetectRunningAgentsUseCase.kt") to setOf("java.io.File"),
    domain("usecase/DiagnosticReport.kt") to setOf("System.getProperty"),
    domain("usecase/IosSimulatorContribution.kt") to setOf("System.getProperty"),
    domain("usecase/OrcaWorktreeReader.kt") to setOf("java.nio.file"),
    domain("usecase/ResolveMultirepoUseCase.kt") to setOf("java.nio.file"),
    domain("usecase/ResolveRepositoryUseCase.kt") to setOf("java.nio.file"),
    domain("usecase/WorktreeEnvironmentCache.kt") to setOf("java.io.File"),
)

val ARGV_EXCEPTIONS: Set<String> = setOf(
    core("domain/usecase/HerdrAppAgentLauncher.kt"),
    core("infrastructure/EditorLaunchers.kt"),
    core("infrastructure/PowerShellUserPath.kt"),
    core("infrastructure/WindowsTerminalLauncher.kt"),
)

val FILE_LENGTH_CAPS: Map<String, Int> = mapOf(
    cli("CommandJson.kt") to 948,
    cli("TaxilaneCli.kt") to 3157,
    core("domain/model/WorktreeError.kt") to 456,
    desktop("AppContainer.kt") to 1015,
    desktop("main.kt") to 453,
    desktop("ui/machine/MachineResources.kt") to 948,
    desktop("ui/projectconfig/ProjectConfigViewModel.kt") to 811,
    desktop("ui/projectconfig/ProjectSettingsView.kt") to 841,
    desktop("ui/shell/AppShell.kt") to 515,
    desktop("ui/shell/ShellViewModel.kt") to 414,
    desktop("ui/shell/Sidebar.kt") to 620,
    desktop("ui/worktree/ProjectWorktrees.kt") to 1295,
    desktop("ui/worktree/WorktreeBoard.kt") to 1275,
    desktop("ui/worktree/WorktreeListPane.kt") to 828,
    desktop("ui/worktree/WorktreeScreen.kt") to 432,
)

val FILE_LENGTH_EXEMPT_FOLDERS: Map<String, String> = mapOf(
    desktop("ui/i18n") to "translation tables: every user-facing text adds a line to the interface and one to each language, and a text belongs next to its translations",
)

val MODEL_VOCABULARY_EXCEPTIONS: Set<String> = setOf(
    "CleanupReport.avdFailures",
    "CleanupReport.composeDown",
    "CleanupReport.composeResources",
    "CleanupReport.composeUnavailable",
    "CleanupReport.deletedAvds",
    "CleanupReport.herdrAppFailures",
    "CleanupReport.herdrFailures",
    "CleanupReport.orcaFailures",
    "Worktree.flutter",
    "Worktree.node",
    "Worktree.pods",
    "Worktree.python",
    "WorktreeRemoval.avds",
    "WorktreeRemoval.compose",
    "WorktreeRemoval.herdrAppFailure",
    "WorktreeRemoval.herdrFailure",
    "WorktreeRemoval.orcaFailure",
)

val RUNNER_CONSTRUCTION_EXCEPTIONS: Set<String> = setOf(
    cli("TaxilaneCli.kt"),
    desktop("AppContainer.kt"),
)

val USE_CASE_DEFAULT_EXCEPTIONS: Map<String, Int> = mapOf(
    "AcquireWorktreeResourceUseCase" to 2,
    "CaptureHeadlessAppUseCase" to 1,
    "CheckInstallationUseCase" to 1,
    "CheckProvisionedFilesUseCase" to 1,
    "CleanUpWorktreesUseCase" to 11,
    "CloseHerdrAppSpacesUseCase" to 1,
    "ConfigureMultirepoUseCase" to 1,
    "CopyWorktreeLaunchCommandUseCase" to 1,
    "CreateGroupUseCase" to 4,
    "CreateTourUseCase" to 2,
    "CreateWorktreeFromBranchUseCase" to 4,
    "CreateWorktreeUseCase" to 4,
    "DeleteUnusedSwiftBuildsUseCase" to 1,
    "DetectInstallChannelUseCase" to 1,
    "DetectRunningAgentsUseCase" to 10,
    "ListComposeProjectsUseCase" to 1,
    "ListDerivedDataUseCase" to 3,
    "ListGradleDaemonsUseCase" to 1,
    "ListWorktreesUseCase" to 1,
    "MeasureDerivedDataUseCase" to 3,
    "MeasureWorktreeSizeUseCase" to 1,
    "OpenGroupInHerdrUseCase" to 1,
    "OpenGroupInOrcaUseCase" to 7,
    "OpenMultirepoAgentInHerdrUseCase" to 1,
    "OpenMultirepoAgentInOrcaUseCase" to 4,
    "OpenWorktreeInHerdrUseCase" to 1,
    "OpenWorktreeInOrcaUseCase" to 8,
    "PrepareWorktreeEnvironmentUseCase" to 4,
    "ProvisionWorktreeUseCase" to 4,
    "ReadAgentActivityUseCase" to 3,
    "ReadGitMetadataFingerprintUseCase" to 1,
    "ReadResourcePoolUseCase" to 3,
    "RegisterProjectUseCase" to 2,
    "RemoveComposeLeftoversUseCase" to 1,
    "RemoveWorktreeUseCase" to 11,
    "RenewWorktreeLeasesUseCase" to 2,
    "ResolveMultirepoUseCase" to 1,
    "ResolveRefreshCadenceUseCase" to 2,
    "ResolveWorktreeEnvironmentUseCase" to 6,
    "RunComposeProjectUseCase" to 1,
    "ShowEmulatorInOrcaUseCase" to 2,
    "StartHeadlessAppUseCase" to 3,
    "StartWorktreeEmulatorUseCase" to 3,
    "StartWorktreeSimulatorUseCase" to 3,
    "TrimDerivedDataUseCase" to 2,
)

val TYPED_THROW_EXCEPTIONS: Set<String> = setOf(
    domain("usecase/ConfigureMultirepoUseCase.kt"),
    domain("usecase/CreateWorktreeFromBranchUseCase.kt"),
    domain("usecase/MigrateLegacyLeftoversUseCase.kt"),
    domain("usecase/PrepareCocoaPodsUseCase.kt"),
    domain("usecase/WorktreeCreation.kt"),
)

val DISCARDED_FAILURE_EXCEPTIONS: Map<String, Int> = mapOf(
    domain("usecase/AcquireWorktreeResourceUseCase.kt") to 1,
    domain("usecase/ComposeProjectUseCases.kt") to 3,
    domain("usecase/DesktopTurnUseCases.kt") to 1,
    domain("usecase/DetectRunningAgentsUseCase.kt") to 1,
    domain("usecase/MeasureDerivedDataUseCase.kt") to 1,
    domain("usecase/OrcaWorktreeReader.kt") to 1,
    domain("usecase/OrcaWorktreeSync.kt") to 1,
    domain("usecase/PhysicalDeviceUseCases.kt") to 1,
    domain("usecase/PrepareCocoaPodsUseCase.kt") to 1,
    domain("usecase/PrepareNodeDependenciesUseCase.kt") to 1,
    domain("usecase/PreparePythonEnvironmentUseCase.kt") to 1,
    domain("usecase/ResolveWorktreeEnvironmentUseCase.kt") to 1,
    domain("usecase/TourUseCases.kt") to 1,
    domain("usecase/WorktreeSimulatorUseCases.kt") to 1,
)

val ENGLISH_TEXT_EXCEPTIONS: Map<String, Map<String, String>> = mapOf(
    domain("usecase/TourScript.kt") to mapOf(
        "Speak to the user in Spanish (español), whatever language this file is written in." to "names the language to the agent in that language",
    ),
)

const val LEGACY_FILE_MANAGER_FAKE_USERS = 97

val SYSTEM_BRANCH_EXCEPTIONS: Map<String, Int> = mapOf(
    desktop("ui/shell/PreferencesWindow.kt") to 1,
    desktop("ui/tray/TrayIcons.kt") to 1,
)
