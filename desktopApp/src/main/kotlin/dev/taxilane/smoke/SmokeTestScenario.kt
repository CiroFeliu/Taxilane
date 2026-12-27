package dev.taxilane.smoke

import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.usecase.CommandLineToolStatus
import dev.taxilane.domain.model.HooksInstallState
import dev.taxilane.ui.projectconfig.ProjectConfigViewModel
import dev.taxilane.ui.projectconfig.SaveOutcome
import dev.taxilane.ui.shell.ClaudeHooksState
import dev.taxilane.ui.shell.HooksAction
import dev.taxilane.ui.shell.TourState
import dev.taxilane.ui.shell.TourStep
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

class SmokeTestScenario(
    private val hooks: ClaudeHooksState,
    private val tour: TourState,
    private val projectForm: () -> ProjectConfigViewModel,
    private val declaredCopies: (repositoryPath: String) -> List<String>,
    private val createWorktree: suspend (config: ProjectConfig, taskId: String) -> Result<Worktree>,
) {
    private val steps = mutableListOf<SmokeStep>()
    private var repairSuggested = false
    private var tourReached: TourStep? = null
    private var tourToolStepShown = false
    private var worktreePath: String? = null
    private var copiedFiles = emptyList<String>()

    suspend fun run(repository: String?, localFiles: List<String>): SmokeTestReport {
        readCommand()
        installCommand()
        installHooks()
        walkTour()
        val project = addProject(repository, localFiles)
        val worktree = project?.let { createWorktree(it) }
        if (project != null && worktree != null) checkFiles(project.config, worktree) else skip(SmokeStepName.CHECK_FILES, "no worktree")
        return SmokeTestReport(
            steps = steps.toList(),
            commandLineTool = hooks.toolStatus,
            hooksState = hooksState(),
            repairSuggested = repairSuggested,
            tourReached = tourReached,
            tourToolStepShown = tourToolStepShown,
            worktreePath = worktreePath,
            copiedFiles = copiedFiles,
        )
    }

    private suspend fun readCommand() {
        hooks.refresh()
        repairSuggested = hooks.suggestsRepairing
        val status = hooks.toolStatus ?: return fail(SmokeStepName.READ_COMMAND, "the command-line tool's state couldn't be read")
        pass(SmokeStepName.READ_COMMAND, describe(status))
    }

    private suspend fun installCommand() {
        val status = hooks.toolStatus ?: return skip(SmokeStepName.INSTALL_COMMAND, "state unknown")
        if (!hooks.offersToolInstallation) return skip(SmokeStepName.INSTALL_COMMAND, "not offered: ${describe(status)}")
        hooks.installTool()
        val error = hooks.toolError ?: hooks.toolReadError
        if (error != null) fail(SmokeStepName.INSTALL_COMMAND, error.messageOrName())
        else pass(SmokeStepName.INSTALL_COMMAND, listOfNotNull(hooks.toolStatus).joinToString(transform = ::describe))
    }

    private fun installHooks() {
        if (!hooks.canChangeHooks) return skip(SmokeStepName.INSTALL_HOOKS, "not offered: the command isn't usable by the hooks")
        val status = hooks.status ?: return fail(SmokeStepName.INSTALL_HOOKS, "the hooks' state couldn't be read: ${problem(hooks.error)}")
        if (status.state == HooksInstallState.INSTALLED) return pass(SmokeStepName.INSTALL_HOOKS, "already installed in ${status.path}")
        hooks.request(HooksAction.INSTALL)
        val pending = hooks.pending ?: return fail(SmokeStepName.INSTALL_HOOKS, "no change was offered: ${problem(hooks.error)}")
        hooks.confirm()
        if (hooksState() == HooksInstallState.INSTALLED) pass(SmokeStepName.INSTALL_HOOKS, "installed in ${pending.path}")
        else fail(SmokeStepName.INSTALL_HOOKS, "the hooks read as ${hooksState()} after installing in ${pending.path}: ${problem(hooks.error)}")
    }

    private fun hooksState(): HooksInstallState? = hooks.status?.state

    private suspend fun walkTour() {
        tour.start()
        if (tour.step == TourStep.EXISTING) tour.restart() else tour.continueFromWelcome()
        if (tour.step == TourStep.TOOL) {
            tourToolStepShown = true
            tour.continueFromTool()
        }
        tourReached = tour.step
        if (tour.step != TourStep.OPEN_AGENT) return fail(SmokeStepName.TOUR, "the tour stopped at ${tour.step}: ${problem(tour.error)}")
        val project = listOfNotNull(tour.project).joinToString { it.config.baseRepositoryPath }
        tour.confirmEnd().onFailure { return fail(SmokeStepName.TOUR, "the tour started but couldn't be ended: ${it.messageOrName()}") }
        tour.close()
        pass(SmokeStepName.TOUR, "reached ${TourStep.OPEN_AGENT} with its sample in $project, then ended")
    }

    private suspend fun addProject(repository: String?, localFiles: List<String>): Project? {
        if (repository.isNullOrBlank()) {
            fail(SmokeStepName.ADD_PROJECT, "$REPOSITORY_VARIABLE isn't set")
            skip(SmokeStepName.CREATE_WORKTREE, "no project")
            return null
        }
        val form = projectForm()
        form.chooseFolder(repository).onFailure {
            fail(SmokeStepName.ADD_PROJECT, "$repository isn't a Git repository: ${it.messageOrName()}")
            skip(SmokeStepName.CREATE_WORKTREE, "no project")
            return null
        }
        localFiles.forEach(form::addSecretFile)
        val outcome = form.submit()
        if (outcome !is SaveOutcome.Saved) {
            fail(SmokeStepName.ADD_PROJECT, "the project for $repository couldn't be saved: ${describeOutcome(outcome)}")
            skip(SmokeStepName.CREATE_WORKTREE, "no project")
            return null
        }
        pass(SmokeStepName.ADD_PROJECT, "${outcome.project.name} with local files ${outcome.project.config.secretFiles}")
        return outcome.project
    }

    private suspend fun createWorktree(project: Project): Worktree? =
        createWorktree(project.config, WORKTREE_TASK_ID).fold(
            onSuccess = { worktree ->
                worktreePath = worktree.path
                pass(SmokeStepName.CREATE_WORKTREE, worktree.path)
                worktree
            },
            onFailure = {
                fail(SmokeStepName.CREATE_WORKTREE, it.messageOrName())
                null
            },
        )

    private fun checkFiles(config: ProjectConfig, worktree: Worktree) {
        val expected = (config.secretFiles + declaredCopies(config.baseRepositoryPath)).filterNot(::isPattern).distinct()
        if (expected.isEmpty()) return fail(SmokeStepName.CHECK_FILES, "no local file was declared to check")
        val base = Paths.get(config.baseRepositoryPath)
        val copy = Paths.get(worktree.path)
        val problems = expected.mapNotNull { entry -> problemWith(entry, base.resolve(entry), copy.resolve(entry)) }
        if (problems.isNotEmpty()) return fail(SmokeStepName.CHECK_FILES, problems.joinToString("; "))
        copiedFiles = expected
        pass(SmokeStepName.CHECK_FILES, expected.joinToString(", "))
    }

    private fun problemWith(entry: String, original: Path, copy: Path): String? = when {
        !Files.exists(original) -> "$entry is missing from the base repository"
        !Files.exists(copy) -> "$entry wasn't copied into ${copy.parent}"
        Files.isDirectory(original) -> null
        !Files.readAllBytes(original).contentEquals(Files.readAllBytes(copy)) -> "$entry differs from the base repository's"
        else -> null
    }

    private fun pass(name: SmokeStepName, detail: String) {
        steps += SmokeStep(name, SmokeStepStatus.PASSED, detail)
    }

    private fun fail(name: SmokeStepName, detail: String) {
        steps += SmokeStep(name, SmokeStepStatus.FAILED, detail)
    }

    private fun skip(name: SmokeStepName, detail: String) {
        steps += SmokeStep(name, SmokeStepStatus.SKIPPED, detail)
    }

    private fun describe(status: CommandLineToolStatus): String = buildString {
        append(status.state.name)
        status.launcher?.let { append(" at ").append(it) }
        if (status.restartNeeded) append(", restart needed")
    }

    private fun isPattern(entry: String): Boolean = entry.any { it in PATTERN_CHARACTERS }

    private fun problem(error: Throwable?): String = listOfNotNull(error).joinToString { it.messageOrName() }

    companion object {
        const val REPOSITORY_VARIABLE = "TAXILANE_SMOKE_TEST_REPOSITORY"
        const val WORKTREE_TASK_ID = "smoke-app"
        private const val PATTERN_CHARACTERS = "*?["
    }
}

internal fun describeOutcome(outcome: SaveOutcome): String = when (outcome) {
    is SaveOutcome.Failed -> outcome.error.messageOrName()
    is SaveOutcome.Invalid -> "invalid ${outcome.firstInvalidField}"
    is SaveOutcome.InvalidRepositoryConfig -> "invalid repository setting ${outcome.field}"
    is SaveOutcome.NeedsPreview -> "the repository change wasn't confirmed"
    is SaveOutcome.Saved -> "saved"
}

private fun Throwable.messageOrName(): String = message ?: this::class.simpleName.orEmpty()
