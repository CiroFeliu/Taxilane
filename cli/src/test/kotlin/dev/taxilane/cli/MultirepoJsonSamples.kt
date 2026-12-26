package dev.taxilane.cli

import dev.taxilane.domain.model.AgentActivity
import dev.taxilane.domain.model.AgentLaunchConfig
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AgentStateSource
import dev.taxilane.domain.model.AgentTool
import dev.taxilane.domain.model.BackgroundShell
import dev.taxilane.domain.model.ClaudeSessionRef
import dev.taxilane.domain.model.Divergence
import dev.taxilane.domain.model.GroupRunnerOpening
import dev.taxilane.domain.model.GroupWorktree
import dev.taxilane.domain.model.KnownMultirepos
import dev.taxilane.domain.model.MainBranch
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.MultirepoDeclaration
import dev.taxilane.domain.model.MultirepoUnavailability
import dev.taxilane.domain.model.PodsInstallNeeded
import dev.taxilane.domain.model.PodsInstallReason
import dev.taxilane.domain.model.PodsPreparation
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.RunnerOpening
import dev.taxilane.domain.model.RunnerOutcome
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.SharedVariablesDeclaration
import dev.taxilane.domain.model.UnavailableMultirepo
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeGroup
import dev.taxilane.domain.model.WorktreeStatus
import dev.taxilane.domain.usecase.AddedRepository
import dev.taxilane.domain.usecase.AgentDetection
import dev.taxilane.domain.usecase.GroupCleanupSelection
import dev.taxilane.domain.usecase.GroupCreation
import dev.taxilane.domain.usecase.GroupKept
import dev.taxilane.domain.usecase.GroupKeptReason
import dev.taxilane.domain.usecase.GroupRepositoryOutcome
import dev.taxilane.domain.usecase.GroupRepositoryResult
import dev.taxilane.domain.usecase.GroupState
import dev.taxilane.domain.usecase.GroupWorktreeState
import dev.taxilane.domain.usecase.MultirepoState
import dev.taxilane.domain.usecase.MultirepoWorktrees
import dev.taxilane.domain.usecase.RegisteredMultirepo
import dev.taxilane.domain.usecase.WorktreesFolderProposal
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

internal object MultirepoJsonSamples {

    private const val BRANCH = "feature/TASK-1"
    private const val BASE_REPOSITORY = "/multi/app"

    private val config = ProjectConfig(BASE_REPOSITORY, "/wt/app", emptyList())
    private val project = Project("app", "Product app", config)
    private val multirepo = Multirepo(
        folder = "/multi",
        declaration = MultirepoDeclaration(
            repos = mapOf("app" to "app"),
            defaultRepos = listOf("app"),
            name = "product",
            env = SharedVariablesDeclaration(mapOf("app" to mapOf("API_PORT" to "{port:api}"))),
        ),
        folderIsRepository = true,
        approved = true,
        localAgent = AgentLaunchConfig(),
    )
    private val unavailable = UnavailableMultirepo("/gone", MultirepoUnavailability.ReadFailed("permission denied"))
    private val listing = multirepoListJson(KnownMultirepos(listOf(multirepo), listOf(unavailable))) { project }
    private val agent = RunningAgent(
        name = "claude",
        state = AgentState.WORKING,
        stateSource = AgentStateSource.HERDR,
        sessions = listOf(ClaudeSessionRef("app-task-1", 42)),
        activity = AgentActivity(AgentTool("Bash", "git status"), "prompt", "message"),
        backgroundShells = listOf(BackgroundShell("sleep 60")),
    )
    private val member = GroupWorktree("app", config, Worktree("/wt/app/TASK-1", BRANCH))
    private val group = WorktreeGroup(BRANCH, listOf(member))
    private val worktree = GroupWorktreeState(
        member,
        MainBranch("develop", "origin/develop"),
        Result.success(WorktreeStatus(uncommittedChanges = 1, upstream = null, mainBranch = Divergence(2, 3), lastCommitAt = null)),
        listOf(agent),
    )
    private val groupState = GroupState(group, listOf(worktree, worktree.copy(status = Result.failure(IllegalStateException("git failed")))))
    private val creation = GroupCreation(
        BRANCH,
        listOf(
            GroupRepositoryResult(
                "app",
                GroupRepositoryOutcome.FAILED,
                path = "/wt/app/TASK-1",
                skippedPostCreateCommands = listOf(listOf("make", "setup")),
                skippedVariables = listOf("API_PORT"),
                error = IllegalStateException("git failed"),
                pods = PodsPreparation(listOf("ios"), listOf(PodsInstallNeeded("ios", PodsInstallReason.CLONE_FAILED)), "no space"),
            ),
        ),
    )
    private val openings = RunnerId.entries.map { runner ->
        RunnerOpening(runner, RunnerOutcome.OPENED, "handle", "claude", "app-task-1", "emulator-5554", "iPhone 17", devicesSkipped = true)
    }

    val byBuilder: Map<String, List<JsonObject>> = mapOf(
        "multirepoJson" to listOf(multirepoJson(multirepo, mapOf("app" to config), mapOf("app" to "develop"))),
        "multirepoListJson" to listOf(listing) + listing.getValue("multirepos").jsonArray.map { it.jsonObject },
        "multirepoTrustJson" to listOf(multirepoTrustJson(multirepo, approved = true, changed = true)),
        "forgottenMultirepoJson" to listOf(forgottenMultirepoJson(unavailable)),
        "sharedVariablesListJson" to listOf(sharedVariablesListJson(multirepo)),
        "registeredMultirepoJson" to listOf(registeredMultirepoJson(RegisteredMultirepo(multirepo, trustedNow = true, listOf(project)))),
        "addedRepositoryJson" to listOf(
            addedRepositoryJson(multirepo, AddedRepository("app", BASE_REPOSITORY, project, registered = true, WorktreesFolderProposal.ACCEPTED)),
        ),
        "groupCreationJson" to listOf(groupCreationJson(creation)),
        "groupStatusJson" to listOf(
            groupStatusJson(
                multirepo,
                MultirepoState(
                    MultirepoWorktrees(emptyList(), listOf(group), listOf(member), mapOf("api" to IllegalStateException("git failed"))),
                    listOf(groupState),
                    listOf(worktree),
                    AgentDetection.NONE,
                ),
                agentsProblem = "ps failed",
            ),
        ),
        "groupCleanJson" to listOf(
            groupCleanJson(
                GroupCleanupSelection(listOf(groupState), listOf(GroupKept(group, "app", GroupKeptReason.AGENT_RUNNING, listOf(agent))), listOf(worktree)),
                dryRun = false,
                removed = listOf("/wt/app/TASK-1"),
                failures = listOf("/wt/app/TASK-1" to "locked"),
            ),
        ),
        "groupOpenJson" to openings.map { groupOpenJson(BRANCH, it.runner, listOf(GroupRunnerOpening("app", "/wt/app/TASK-1", Result.success(it)), failedOpening)) },
        "multirepoAgentOpenJson" to openings.map { multirepoAgentOpenJson(multirepo, it) },
    )

    private val failedOpening: GroupRunnerOpening
        get() = GroupRunnerOpening("api", "/wt/api/TASK-1", Result.failure(IllegalStateException("no pane")))
}
