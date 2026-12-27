package dev.taxilane

import dev.taxilane.domain.FakeClipboardWriter
import dev.taxilane.domain.FakeGitRepositories
import dev.taxilane.domain.FakeReleaseSource
import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.EnginePorts
import dev.taxilane.domain.io.ReleaseSource
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.ScriptedShellCommandExecutor
import dev.taxilane.engine.fakeEnginePorts
import dev.taxilane.infrastructure.SystemHostEnvironment
import java.io.File
import java.nio.file.Files

class WiringWorld(private val variables: Map<String, String> = emptyMap()) : AutoCloseable {

    val home: File = Files.createTempDirectory("wiring-").toFile().canonicalFile
    val repository = "/home/dev/projects/main-repo"
    val main = Worktree(repository, "develop", isMain = true)
    val task = Worktree("/home/dev/projects/worktrees/TASK-123", "feature/TASK-123")
    val config = ProjectConfig(repository, "/home/dev/projects/worktrees", secretFiles = emptyList())
    val project = Project("main-repo", "main-repo", config)
    val git = FakeGitRepositories()
    val files = InMemoryFileManager()
    val clipboard = FakeClipboardWriter()

    val executor: ShellCommandExecutor = object : ScriptedShellCommandExecutor() {
        override suspend fun respond(command: List<String>, workingDirectory: String?): CommandResult = answer(command, workingDirectory?.replace('\\', '/'))

        private suspend fun answer(command: List<String>, workingDirectory: String?): CommandResult =
            when {
                "--git-dir" in command -> directories(command, workingDirectory.orEmpty())
                "--symbolic-full-name" in command -> FakeShellCommandExecutor.success(command, "refs/heads/${command.last()}\n")
                "ls-files" in command -> FakeShellCommandExecutor.success(command, "local.properties\u0000")
                else -> git.respond(command, workingDirectory)
            }
    }

    init {
        repositoryAt(repository).worktrees[task.path] = task.branch
    }

    fun repositoryAt(path: String): FakeGitRepositories.Repository {
        files.createDirectory("$path/.git")
        return git.repository(path)
    }

    fun container(
        ports: EnginePorts = fakeEnginePorts(executor = executor, fileManager = files),
        releases: ReleaseSource = FakeReleaseSource { Result.success(emptyList()) },
    ): AppContainer = AppContainer(
        SystemHostEnvironment(HostOs.MACOS, mapOf("PATH" to "/usr/bin") + variables, home.path, loginShell = null, userBinFolders = emptyList()),
        DesktopSystem({ _, _, _ -> ports }, clipboard, releases),
    )

    override fun close() {
        home.deleteRecursively()
    }

    private fun directories(command: List<String>, directory: String): CommandResult {
        val owner = git.repositories.firstOrNull { it.base == directory || directory in it.worktrees }
            ?: return FakeShellCommandExecutor.failure(command, stderr = "fatal: not a git repository")
        val common = "${owner.base}/.git"
        val admin = if (directory == owner.base) common else "$common/worktrees/${directory.substringAfterLast('/')}"
        return FakeShellCommandExecutor.success(command, "$admin\n$common\n")
    }
}
