package dev.taxilane.contract

import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.usecase.ListWorktreesUseCase
import dev.taxilane.infrastructure.NioFileManager
import dev.taxilane.infrastructure.ProcessBuilderShellCommandExecutor
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class RealGitContractTest : GitContract() {

    private val folder: Path = createTempDirectory("git-contract").toRealPath()

    override val executor: ShellCommandExecutor = ProcessBuilderShellCommandExecutor(path = null)
    override val root: String = folder.toString().replace('\\', '/')
    override val environment: Map<String, String> = mapOf(
        "GIT_CONFIG_GLOBAL" to Files.createFile(folder.resolve("empty-gitconfig")).toString(),
        "GIT_CONFIG_NOSYSTEM" to "1",
    )

    private fun run(directory: String, vararg args: String) {
        val result = runBlocking { executor.executeWithin(listOf("git", *args), 30.seconds, directory, environment) }
        assertTrue(result.isSuccess, "git ${args.joinToString(" ")}: ${result.stderr}")
    }

    override fun repository(path: String, mainBranch: String) {
        Files.createDirectories(Path.of(path))
        run(path, "init", "--quiet", "--initial-branch", mainBranch)
        run(path, "-c", "user.name=Contract", "-c", "user.email=contract@example.com", "-c", "commit.gpgsign=false", "commit", "--quiet", "--allow-empty", "-m", "initial")
    }

    override fun branch(repository: String, name: String) = run(repository, "branch", name)

    override fun folder(path: String) {
        Files.createDirectories(Path.of(path))
    }

    @Test
    fun `a submodule lists its own worktrees and a folder inside it lists none`() {
        repository("$root/library", "main")
        repository(base, "develop")
        run(base, "-c", "protocol.file.allow=always", "submodule", "add", "--quiet", "$root/library", "lib")
        folder("$base/lib/app")
        fun list(path: String) = runBlocking { ListWorktreesUseCase(ProjectConfig(path, "$root/worktrees", emptyList()), executor)() }

        assertEquals(listOf("$base/lib"), list("$base/lib").getOrThrow().map { it.path })
        assertIs<WorktreeError.RepositoryNotFound>(list("$base/lib/app").exceptionOrNull())
    }

    @AfterTest
    fun deleteFolder() {
        NioFileManager().deleteRecursively(folder.toString())
    }
}
