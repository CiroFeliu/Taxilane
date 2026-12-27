package dev.taxilane.ui

import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AgentStateSource
import dev.taxilane.HerdrAppUseCases
import dev.taxilane.domain.model.HerdrAppError
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.RunnerOutcome
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.ui.actions.ActionEntry
import dev.taxilane.ui.actions.ActionId
import dev.taxilane.ui.actions.Availability
import dev.taxilane.ui.actions.GroupActionContext
import dev.taxilane.ui.actions.OpenTarget
import dev.taxilane.ui.actions.ViewActionContext
import dev.taxilane.ui.actions.groupCatalog
import dev.taxilane.ui.actions.viewCatalog
import dev.taxilane.ui.actions.viewOverflow
import dev.taxilane.ui.i18n.EnglishStrings
import dev.taxilane.ui.i18n.SpanishStrings
import dev.taxilane.ui.i18n.describe
import dev.taxilane.ui.i18n.herdrAppDetail
import dev.taxilane.ui.multirepo.MultirepoNotice
import dev.taxilane.ui.multirepo.multirepoNoticeMessage
import dev.taxilane.ui.worktree.AgentFocusTarget
import dev.taxilane.ui.worktree.HerdrAppRemovals
import dev.taxilane.ui.worktree.WorktreeSuccess
import dev.taxilane.ui.worktree.agentFocusTarget
import dev.taxilane.ui.worktree.runner
import dev.taxilane.ui.worktree.successMessage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class HerdrAppDesktopTest {

    private val path = "/home/dev/projects/TASK-123"

    @Test
    fun `the outcome of opening in the Herdr app is told in English and Spanish`() {
        val outcomes = RunnerOutcome.entries.map { WorktreeSuccess.OpenedInHerdrApp(path, it) }

        assertEquals(
            listOf(
                "Opened \"TASK-123\" in the Herdr app with its agent",
                "\"TASK-123\" was open in the Herdr app without an agent; started its agent in a new tab",
                "\"TASK-123\" already had an agent running in the Herdr app; switched to it",
                "\"TASK-123\" already had an agent running in the Herdr app; switched to it",
            ),
            outcomes.map { EnglishStrings.successMessage(it) },
        )
        assertTrue(outcomes.map { SpanishStrings.successMessage(it) }.all { "app de Herdr" in it && "TASK-123" in it })
    }

    @Test
    fun `an agent that didn't start in the Herdr app is an error naming its terminal`() {
        val error = HerdrAppError.AgentNotStarted("t42", "claude")

        assertTrue("t42" in EnglishStrings.describe(error).summary)
        assertTrue("t42" in SpanishStrings.describe(error).summary)
    }

    @Test
    fun `multirepo notices name the Herdr app for every outcome and for groups`() {
        val agent = RunnerOutcome.entries.map { EnglishStrings.multirepoNoticeMessage(MultirepoNotice.AgentOpened(RunnerId.HERDR_APP, it)) }
        val group = MultirepoNotice.GroupOpened("TASK-123", listOf("app" to RunnerOutcome.OPENED, "api" to RunnerOutcome.FOCUSED), withoutDevices = emptyList(), RunnerId.HERDR_APP)

        assertTrue(agent.all { "Herdr app" in it })
        assertEquals(3, agent.toSet().size)
        assertEquals("TASK-123 opened in the Herdr app: agent started in app; running agent focused in api", EnglishStrings.multirepoNoticeMessage(group))
        assertEquals("TASK-123 abierto en la app de Herdr: agente iniciado en app; agente en marcha enfocado en api", SpanishStrings.multirepoNoticeMessage(group))
        assertTrue("Orca" in EnglishStrings.multirepoNoticeMessage(group.copy(runner = RunnerId.ORCA)))
    }

    @Test
    fun `a Herdr app agent shows the app as its runner and state source`() {
        val agent = RunningAgent("claude", AgentState.BLOCKED, stateSource = AgentStateSource.HERDR_APP, herdrAppTerminal = "t1")

        assertEquals(RunnerId.HERDR_APP, agent.runner())
        assertEquals(AgentFocusTarget("claude", RunnerId.HERDR_APP, herdrAppTerminal = "t1"), agentFocusTarget(listOf(agent)))
        assertEquals(RunnerId.HERDR_APP, RunningAgent("claude", herdrAppTerminal = "t2").runner())
        assertEquals("State from the Herdr app", EnglishStrings.agentStateSource(AgentStateSource.HERDR_APP))
        assertEquals("Estado de la app de Herdr", SpanishStrings.agentStateSource(AgentStateSource.HERDR_APP))
    }

    @Test
    fun `with the Herdr app in use a group header opens all in it first, then Herdr and Orca`() {
        val catalog = groupCatalog(
            GroupActionContext(orcaInstalled = true, isOpeningInOrca = false, defaultRunner = RunnerId.HERDR_APP, herdrAppInstalled = true),
            EnglishStrings,
        )

        assertEquals(ActionId.OpenAll(OpenTarget.HERDR_APP), catalog.primary.id)
        assertEquals(listOf(OpenTarget.HERDR, OpenTarget.ORCA, OpenTarget.HERDR_APP), catalog.opens.map { (it.id as ActionId.OpenAll).target })
        val others = assertIs<ActionEntry.Nested>(catalog.overflowEntries(EnglishStrings).first())
        assertEquals(listOf("Herdr", "Orca"), others.entries.map { (it as ActionEntry.Run).label })
    }

    @Test
    fun `a group already opening in the Herdr app can't be opened again, and without the app it isn't offered`() {
        val opening = groupCatalog(GroupActionContext(orcaInstalled = false, isOpeningInOrca = false, herdrAppInstalled = true, isOpeningInHerdrApp = true), EnglishStrings)
        val missing = groupCatalog(GroupActionContext(orcaInstalled = false, isOpeningInOrca = false), EnglishStrings)

        assertEquals(Availability.Disabled(EnglishStrings.openingReason), opening.find(ActionId.OpenAll(OpenTarget.HERDR_APP))?.availability)
        assertEquals(Availability.Hidden, missing.find(ActionId.OpenAll(OpenTarget.HERDR_APP))?.availability)
    }

    @Test
    fun `with the Herdr app in use the multirepo agent opens in it first, then Herdr and Orca`() {
        val view = viewCatalog(
            ViewActionContext(
                isMultirepo = true,
                isProjectView = false,
                createBlocked = null,
                cleanUpBlocked = null,
                orcaInstalled = true,
                defaultRunner = RunnerId.HERDR_APP,
                herdrAppInstalled = true,
            ),
            EnglishStrings,
        )

        val overflow = viewOverflow(view, EnglishStrings)
        assertEquals(ActionId.OpenMultirepoAgent(OpenTarget.HERDR_APP), assertIs<ActionEntry.Run>(overflow[0]).spec.id)
        assertEquals(listOf("Herdr", "Orca"), assertIs<ActionEntry.Nested>(overflow[1]).entries.map { (it as ActionEntry.Run).label })
    }

    @Test
    fun `a newer lookup of the app's spaces wins over a slower earlier one`() {
        val scope = TestScope()
        val slow = CompletableDeferred<Set<String>>()
        val removals = HerdrAppRemovals(scope, HerdrAppUseCases(open = { _, _, _ -> Result.failure(HerdrAppError.NotInstalled) }, withHolders = { paths -> if (paths == listOf("A")) slow.await() else paths.toSet() }))

        removals.lookUp(listOf("A"))
        scope.runCurrent()
        removals.lookUp(listOf("B", "C"))
        scope.runCurrent()
        slow.complete(setOf("A"))
        scope.runCurrent()

        assertEquals(setOf("B", "C"), removals.holderPaths)
    }

    @Test
    fun `a close failure's detail is the command's own text or a translated description`() {
        assertEquals("no space", SpanishStrings.herdrAppDetail(HerdrAppError.CommandFailed(listOf("herdr-app"), "no space")))
        assertEquals("La app de Herdr no está instalada.", SpanishStrings.herdrAppDetail(HerdrAppError.NotInstalled))
        assertEquals("The Herdr app couldn't do what was asked.", EnglishStrings.describe(HerdrAppError.CommandFailed(emptyList(), "x")).summary)
    }

    @Test
    fun `opening a multirepo's agent in Herdr or Orca says what happened to it`() {
        fun messages(runner: RunnerId) = RunnerOutcome.entries.associateWith { EnglishStrings.multirepoNoticeMessage(MultirepoNotice.AgentOpened(runner, it)) }

        assertEquals(EnglishStrings.multirepoAgentOpened, messages(RunnerId.HERDR)[RunnerOutcome.OPENED])
        assertEquals(EnglishStrings.multirepoAgentFocused, messages(RunnerId.HERDR)[RunnerOutcome.ALREADY_OPEN])
        assertEquals(EnglishStrings.multirepoAgentStartedInOrca, messages(RunnerId.ORCA)[RunnerOutcome.OPENED])
        assertEquals(EnglishStrings.multirepoAgentFocusedInOrca, messages(RunnerId.ORCA)[RunnerOutcome.ALREADY_OPEN])
    }
}
