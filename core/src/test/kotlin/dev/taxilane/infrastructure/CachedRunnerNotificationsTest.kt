package dev.taxilane.infrastructure

import dev.taxilane.domain.model.AgentRunner
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.RunnerNotifications
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class CachedRunnerNotificationsTest {

    @Test
    fun `the runners' settings are read once a minute`() = runTest {
        var clock = 0L
        var herdr = true
        var app = true
        val alerts = true
        var orcaReads = 0
        val source = CachedRunnerNotifications(
            herdrNotifiesOnDesktop = { herdr },
            orcaNotifiedStates = {
                orcaReads++
                setOf(AgentState.DONE)
            },
            herdrAppWindowRunning = { app },
            herdrAppAlertsOn = { alerts },
            now = { clock },
        )

        val stopped = RunnerNotifications.STOPPED_STATES
        assertEquals(RunnerNotifications(herdr = stopped, orca = setOf(AgentState.DONE), herdrApp = stopped), source.read())
        herdr = false
        app = false
        clock = 59_999
        assertEquals(RunnerNotifications.STOPPED_STATES, source.read().herdr)
        clock = 60_000
        assertEquals(RunnerNotifications(orca = setOf(AgentState.DONE)), source.read())
        assertEquals(2, orcaReads)
    }

    @Test
    fun `the Herdr app notifies while its window runs with alerts on, checked every few seconds`() = runTest {
        var clock = 0L
        var window = true
        var alerts = true
        var windowReads = 0
        val source = CachedRunnerNotifications({ false }, { emptySet() }, { windowReads++; window }, { alerts }, now = { clock })

        assertEquals(RunnerNotifications.STOPPED_STATES, source.read().herdrApp)
        window = false
        clock = 4_999
        assertEquals(RunnerNotifications.STOPPED_STATES, source.read().herdrApp)
        clock = 5_000
        assertEquals(emptySet(), source.read().herdrApp)
        window = true
        alerts = false
        clock = 10_000
        assertEquals(emptySet(), source.read().herdrApp)
        assertEquals(3, windowReads)
    }

    @Test
    fun `a Herdr app that doesn't answer counts as not notifying`() = runTest {
        val source = CachedRunnerNotifications({ false }, { emptySet() }, { awaitCancellation() }, { true }, now = { 0L })

        assertEquals(emptySet(), source.read().herdrApp)
    }

    @Test
    fun `a runner notifies only the states it was set to`() {
        val runners = RunnerNotifications(herdr = setOf(AgentState.BLOCKED), orca = setOf(AgentState.DONE))

        assertEquals(true, runners.notifies(AgentRunner.HERDR, AgentState.BLOCKED))
        assertEquals(false, runners.notifies(AgentRunner.HERDR, AgentState.DONE))
        assertEquals(true, runners.notifies(AgentRunner.ORCA, AgentState.DONE))
        assertEquals(false, runners.notifies(AgentRunner.ORCA, AgentState.BLOCKED))
        assertEquals(false, runners.notifies(null, AgentState.DONE))
        assertEquals(false, runners.notifies(AgentRunner.HERDR_APP, AgentState.DONE))
        assertEquals(true, RunnerNotifications(herdrApp = setOf(AgentState.DONE)).notifies(AgentRunner.HERDR_APP, AgentState.DONE))
    }
}
