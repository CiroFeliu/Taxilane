package dev.taxilane.cli

import dev.taxilane.domain.FakeAndroidSdk
import dev.taxilane.domain.FakeAppleSimulators
import dev.taxilane.domain.FakeDerivedDataSource
import dev.taxilane.domain.FakeEnvironmentStateStore
import dev.taxilane.domain.FakeGitRepositories
import dev.taxilane.domain.FakeGradleDaemonSource
import dev.taxilane.domain.FakeHerdrConfigSource
import dev.taxilane.domain.FakeKmpTestWiring
import dev.taxilane.domain.FakeMachineCapacity
import dev.taxilane.domain.FakeMultirepoSource
import dev.taxilane.domain.FakeOrcaClient
import dev.taxilane.domain.FakePortProbe
import dev.taxilane.domain.FakeProjectRepository
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeResourceLimitsRepository
import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.model.MultirepoDeclaration
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.ResourceSettings
import dev.taxilane.engine.TaxilaneEngine

internal class MultirepoStatusFixture {

    val home = "/home/dev"
    val repository = "$home/projects/main-repo"
    val folder = "$home/projects/product"
    val app = "$folder/product-app"
    val api = "$folder/product-api"
    val worktrees = "$home/projects/product-worktrees"
    val git = FakeGitRepositories()
    val files = InMemoryFileManager()
    val projects = listOf("main-repo" to repository, "product-app" to app).map { (name, path) ->
        Project(name, name, ProjectConfig(path, "$path-worktrees", emptyList()))
    }
    val declaration = MultirepoDeclaration(
        repos = linkedMapOf("app" to "product-app", "api" to "product-api"),
        worktreesRoot = "../product-worktrees",
        defaultRepos = listOf("app", "api"),
    )
    val err = StringBuilder()

    init {
        repositoryAt(repository)
        with(git) {
            repositoryAt(app).worktree("$worktrees/app/TASK-1", "feature/TASK-1")
            repositoryAt(api).worktree("$worktrees/api/TASK-1", "feature/TASK-1").worktree("$worktrees/api/loose", "feature/LOOSE")
        }
    }

    fun repositoryAt(path: String): FakeGitRepositories.Repository {
        files.createDirectory("$path/.git")
        files.writeText("$path/.git/HEAD", "ref: refs/heads/develop")
        return git.repository(path)
    }

    fun repositoryNamed(path: String): FakeGitRepositories.Repository = git.repositories.single { it.base == path }

    fun engine() = TaxilaneEngine(
        cliEnginePorts(
            executor = git,
            fileManager = files,
            projectRepository = FakeProjectRepository(projects),
            provisioningSource = FakeRepositoryProvisioningSource(),
            gradleDaemons = FakeGradleDaemonSource(),
            gradleUserHome = "$home/.gradle",
            environmentStateStore = FakeEnvironmentStateStore(),
            portProbe = FakePortProbe(),
            androidSdk = FakeAndroidSdk(),
            appleSimulators = FakeAppleSimulators(),
            kmpTestWiring = FakeKmpTestWiring(),
            resourceLimits = FakeResourceLimitsRepository(ResourceSettings()),
            machineCapacity = FakeMachineCapacity(),
            derivedData = FakeDerivedDataSource(),
            herdrConfig = FakeHerdrConfigSource(),
            orca = FakeOrcaClient(installed = false),
            multirepos = FakeMultirepoSource(mapOf(folder to declaration)),
            environment = hostEnvironment(home),
        ),
    )

    fun run(output: Appendable, workingDirectory: String, vararg args: String): Int = TaxilaneCli(
        engine = engine(),
        workingDirectory = workingDirectory,
        out = output,
        err = err,
        canonicalPath = { it.trimEnd('/') },
        environment = hostEnvironment(home),
    ).run(args.toList())
}
