package dev.taxilane.ui.worktree

import dev.taxilane.domain.FakeShellPreferenceRepository
import dev.taxilane.domain.model.AgentSessionDetails
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.OrcaPane
import dev.taxilane.domain.model.OrcaWorkspace
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.AgentStateSource
import dev.taxilane.ui.i18n.EnglishStrings
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AgentSessionLineModelTest {

    private val now = Instant.parse("2026-12-26T12:00:00Z")

    private fun session(title: String?, state: AgentState, minutes: Long? = null, pane: String? = "w1:$title") = RunningAgent(
        "claude",
        state,
        herdrPaneId = pane,
        details = AgentSessionDetails(title = title, stateSince = minutes?.let { now.minus(Duration.ofMinutes(it)).toEpochMilli() }),
    )

    @Test
    fun `a line has the session's state, name and time`() {
        val line = agentSessionLine(session("Release notes", AgentState.BLOCKED, 12), null, now, EnglishStrings)!!

        assertEquals("Claude · needs you", line.indicator.label)
        assertEquals("Release notes", line.name)
        assertEquals("12 min", line.time)
        assertTrue(line.indicator.focusable)
    }

    @Test
    fun `a line without a title or a time shows the agent's name and no time`() {
        val line = agentSessionLine(session(null, AgentState.WORKING, pane = null), null, now, EnglishStrings)!!

        assertEquals("Claude", line.name)
        assertNull(line.time)
        assertFalse(line.indicator.focusable)
    }

    @Test
    fun `lines go by urgency and then by name`() {
        val sessions = listOf(session("b", AgentState.WORKING), session("a", AgentState.WORKING), session("z", AgentState.BLOCKED))

        assertEquals(listOf("z", "a", "b"), bySession(sessions).map(::sessionName))
    }

    @Test
    fun `the tooltip names the sessions only when there are several`() {
        val waiting = session("Release notes", AgentState.BLOCKED)
        val untitled = session(null, AgentState.WORKING)

        val several = agentIndicator(listOf(untitled, waiting), null, now, EnglishStrings, clickToFocus = true)!!.tooltip.lines()
        assertEquals(listOf("Release notes: Claude · needs you · in Herdr — click to focus", "Claude · working · in Herdr"), several.take(2))

        val alone = agentIndicator(listOf(waiting), null, now, EnglishStrings, clickToFocus = true)!!.tooltip.lines()
        assertEquals("Claude · needs you · in Herdr — click to focus", alone.first())
    }

    @Test
    fun `a session in Orca is focused by its own terminal and the row's agent isn't`() {
        val pane = OrcaPane(OrcaWorkspace.Worktree("/projects/app"), "t1:l1")
        val agent = RunningAgent("claude", AgentState.WORKING, stateSource = AgentStateSource.ORCA, details = AgentSessionDetails(orcaPane = pane))

        assertEquals(AgentFocusTarget("claude", RunnerId.ORCA, orcaPane = pane), sessionFocusTarget(agent))
        assertNull(agentFocusTarget(listOf(agent))!!.orcaPane)
        assertNull(sessionFocusTarget(RunningAgent("claude")))
        assertEquals(pane, sessionFocusTarget(agent.copy(stateSource = AgentStateSource.CLAUDE_CODE))!!.orcaPane)
    }

    @Test
    fun `a session whose Orca terminal isn't known doesn't offer to focus another one`() {
        val agent = RunningAgent("claude", AgentState.WORKING, stateSource = AgentStateSource.ORCA)

        assertNull(sessionFocusTarget(agent))
        assertFalse(agentSessionLine(agent, null, now, EnglishStrings)!!.indicator.focusable)
    }

    @Test
    fun `expanded sessions are saved and the worktrees that are gone forgotten`() {
        val preferences = FakeShellPreferenceRepository(expandedSessions = setOf("/gone", "/a"))
        val expanded = ExpandedSessions(preferences)
        assertTrue("/a" in expanded)

        expanded.toggle("/b", existing = null)
        assertEquals(setOf("/gone", "/a", "/b"), preferences.expandedSessions)

        expanded.toggle("/a", existing = setOf("/a", "/b"))
        assertEquals(setOf("/b"), preferences.expandedSessions)
        assertFalse("/a" in expanded)
    }

    @Test
    fun `only the line that holds the keyboard focus releases it`() {
        val focus = SessionKeyboardFocus()
        assertFalse(focus.isHeld)

        focus.update("a", focused = true)
        focus.update("b", focused = false)
        assertTrue(focus.isHeld)

        focus.update("a", focused = false)
        assertFalse(focus.isHeld)
    }
}
