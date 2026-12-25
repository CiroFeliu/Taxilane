package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.InstallationFinding
import dev.taxilane.domain.model.MultirepoProblem
import dev.taxilane.domain.model.ProviderToolProblem
import dev.taxilane.domain.model.UnavailableLocalFile
import dev.taxilane.domain.model.UnavailableReason

internal fun InstallationFinding.paths(): List<String> = when (this) {
    is InstallationFinding.Git -> listOfNotNull(location)
    is InstallationFinding.PathSource -> listOfNotNull(shell)
    is InstallationFinding.TaxilaneCommand -> listOfNotNull(launcher, folder)
    is InstallationFinding.Hooks -> listOf(settingsPath)
    is InstallationFinding.AgentTool -> listOfNotNull(location)
    is InstallationFinding.HerdrPluginCheck -> listOfNotNull(status.plugin?.root)
    is InstallationFinding.ProjectFiles -> unavailable.flatMap { it.paths() } + basePath
    is InstallationFinding.ProviderTool -> listOfNotNull(location) + problem?.paths().orEmpty()
    is InstallationFinding.NotificationHelper -> listOfNotNull(executable)
    is InstallationFinding.AndroidSkill -> folders
    is InstallationFinding.MultirepoCheck -> problems.flatMap { it.paths() } + folder
}

private val LABELLED_PATH = Regex("^[^/\\\\~]+ \\((.+)\\)$")

private fun withoutLabel(searched: String): String = LABELLED_PATH.replace(searched, "$1")

private fun UnavailableLocalFile.paths(): List<String> =
    listOf(path, fullPath) + listOfNotNull((reason as? UnavailableReason.BrokenLink)?.target)

private fun ProviderToolProblem.paths(): List<String> = when (this) {
    is ProviderToolProblem.NotFound -> searched.map(::withoutLabel)
    is ProviderToolProblem.JavaHomeInvalid -> listOf(javaHome)
    is ProviderToolProblem.JavaNotInstalled -> searched.map(::withoutLabel)
    is ProviderToolProblem.GradleJavaHomeInvalid -> listOf(javaHome, propertiesFile)
    is ProviderToolProblem.DaemonCriteriaUnreadable -> listOf(path)
    is ProviderToolProblem.Unusable,
    ProviderToolProblem.NeedsMacOs,
    ProviderToolProblem.NoAndroidVirtualDevice,
    ProviderToolProblem.NoIosRuntime,
    is ProviderToolProblem.ProvidersUnreadable,
    is ProviderToolProblem.JavaTooOld,
    is ProviderToolProblem.GradleTooOld,
    is ProviderToolProblem.AndroidGradlePluginNeedsJava,
    is ProviderToolProblem.TooOld,
    is ProviderToolProblem.DaemonNotRunning,
    -> emptyList()
}

private fun MultirepoProblem.paths(): List<String> = when (this) {
    is MultirepoProblem.InvalidDeclaration -> listOf(path)
    is MultirepoProblem.ReadFailed -> listOf(path)
    is MultirepoProblem.RepositoryMissing -> listOf(path)
    is MultirepoProblem.GroupWorktreeMissing -> listOf(path)
    MultirepoProblem.DeclarationMissing, MultirepoProblem.NotTrusted, is MultirepoProblem.ListingFailed -> emptyList()
}
