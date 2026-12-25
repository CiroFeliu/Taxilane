package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.ApprovalDecision
import dev.taxilane.domain.io.RepositoryApproval
import dev.taxilane.domain.io.RepositoryTrust
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RepositoryApprovalSubject
import dev.taxilane.domain.model.WorktreeError

internal suspend fun settleApproval(
    config: ProjectConfig,
    trust: RepositoryTrust,
    approval: RepositoryApproval,
    subject: RepositoryApprovalSubject,
): Boolean {
    val repository = config.baseRepositoryPath
    val alreadyApproved = trust.isApproved(repository, subject)
    val approvedNow = !alreadyApproved && approval.decide(repository, subject) == ApprovalDecision.APPROVE
    if (approvedNow) trust.approve(repository, subject)
    return alreadyApproved || approvedNow
}

internal suspend fun runPostCreateCommandsIfApproved(
    executor: ShellCommandExecutor,
    approved: Boolean,
    worktreePath: String,
    subject: RepositoryApprovalSubject,
): SkippedConfiguration {
    if (!approved) return SkippedConfiguration(subject.commands, subject.variableNames)
    runPostCreateCommands(executor, worktreePath, subject.commands)
    return SkippedConfiguration()
}

private suspend fun runPostCreateCommands(
    executor: ShellCommandExecutor,
    worktreePath: String,
    commands: List<List<String>>,
) {
    commands.forEach { command ->
        val result = try {
            executor.executeWithin(command = command, timeout = CommandTimeouts.INSTALL, workingDirectory = worktreePath)
        } catch (error: CommandExecutionException) {
            throw WorktreeError.PostCreateCommandFailed(worktreePath, command, null, error.cause.message ?: error.message).also { it.addSuppressed(error) }
        }
        if (!result.isSuccess) {
            throw WorktreeError.PostCreateCommandFailed(worktreePath, command, result.exitCode, result.stderr)
        }
    }
}
