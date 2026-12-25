package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeAgentSessionStore
import dev.taxilane.domain.FakeRunnerNotificationSource
import dev.taxilane.domain.RecordingSystemNotifier
import dev.taxilane.domain.io.AgentSessionStore
import dev.taxilane.domain.io.NoNotificationImages
import dev.taxilane.domain.io.PendingNotificationStore
import dev.taxilane.domain.model.AgentSessionRecord
import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AppLanguage
import dev.taxilane.domain.model.NotificationPreferences
import dev.taxilane.domain.model.NotifiedWorktree
import dev.taxilane.domain.model.PendingSession
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PendingNotificationChecksTest {
    private val login = NotifiedWorktree("api", "api", "/home/dev/projects/TASK-1", "feature/login")
    private val search = NotifiedWorktree("api", "api", "/home/dev/projects/TASK-2", "feature/search")
    private val grace = AgentNotificationTracker.GRACE_MILLIS
    private val retry = 2_000L
    private val retryLimit = 30_000L

    private var stored = emptyList<PendingSession>()
    private val store = object : PendingNotificationStore {
        override fun <T> update(block: (List<PendingSession>) -> Pair<List<PendingSession>, T>): T {
            val (next, result) = block(stored)
            stored = next
            return result
        }
    }
    private val records = FakeAgentSessionStore()
    private val unreadable = mutableSetOf<String>()
    private val sessions = object : AgentSessionStore by records {
        override fun list(worktreePath: String): List<AgentSessionRecord> {
            if (worktreePath in unreadable) throw IOException("Permission denied")
            return records.list(worktreePath).also { afterRead() }
        }
    }
    private val notifier = RecordingSystemNotifier()
    private var clock = 1_000L
    private var afterRead: () -> Unit = {}

    private val pending = PendingAgentNotifications(
        store = store,
        sessions = sessions,
        sessionState = { it.state },
        herdrAgents = { emptyList() },
        runners = FakeRunnerNotificationSource(),
        notifier = notifier,
        images = NoNotificationImages,
        preferences = { NotificationPreferences() },
        language = { AppLanguage.ENGLISH },
        appRunning = { false },
        now = { clock },
    )

    private fun record(worktree: NotifiedWorktree, id: String, state: AgentState) =
        records.write(worktree.worktreePath, AgentSessionRecord(id, "claude", state, clock, pid = 10))

    private fun block(worktree: NotifiedWorktree, id: String) {
        record(worktree, id, AgentState.BLOCKED)
        pending.schedule(id, worktree)
    }

    private fun duringNextRead(action: () -> Unit) {
        afterRead = {
            afterRead = {}
            action()
        }
    }

    @Test
    fun `a session scheduled during a check is notified after its own grace period`() = runTest {
        block(login, "s1")
        clock += grace
        duringNextRead { block(search, "s2") }

        assertEquals(clock + grace, pending.notifyDue())
        assertEquals(listOf("s2"), stored.map { it.sessionId })
        clock += grace
        assertNull(pending.notifyDue())

        assertEquals(2, notifier.shown.size)
        assertTrue(stored.isEmpty())
    }

    @Test
    fun `a session seen working and scheduled again during the check stays pending`() = runTest {
        block(login, "s1")
        record(login, "s1", AgentState.WORKING)
        clock += grace
        duringNextRead { block(login, "s1") }

        assertEquals(clock + grace, pending.notifyDue())

        assertEquals(listOf(PendingSession("s1", login, clock)), stored)
        assertTrue(notifier.shown.isEmpty())
    }

    @Test
    fun `the next check is the earliest among the sessions kept`() = runTest {
        block(login, "s1")
        clock += 3_000
        block(login, "s2")
        clock = 1_000 + grace
        duringNextRead { block(search, "s3") }

        assertEquals(4_000 + grace, pending.notifyDue())

        assertEquals(listOf("s2", "s3"), stored.map { it.sessionId })
    }

    @Test
    fun `while no grace period has ended the next check is the end of the first one`() = runTest {
        block(login, "s1")
        clock += 3_000
        block(search, "s2")

        assertEquals(1_000 + grace, pending.notifyDue())
        assertEquals(listOf("s1", "s2"), stored.map { it.sessionId })
    }

    @Test
    fun `sessions whose record is gone are removed without notifying`() = runTest {
        pending.schedule("gone", login)
        clock += grace

        assertNull(pending.notifyDue())

        assertTrue(stored.isEmpty())
        assertTrue(notifier.shown.isEmpty())
    }

    @Test
    fun `a session that can't be read doesn't stop the others and is tried again`() = runTest {
        block(login, "s1")
        block(search, "s2")
        unreadable += login.worktreePath
        clock += grace

        assertEquals(clock + retry, pending.notifyDue())
        assertEquals(1, notifier.shown.size)
        assertEquals(listOf("s1"), stored.map { it.sessionId })

        unreadable.clear()
        clock += retry
        assertNull(pending.notifyDue())
        assertEquals(2, notifier.shown.size)
        assertTrue(stored.isEmpty())
    }

    @Test
    fun `a session isn't judged by another one's check before its own grace period ends`() = runTest {
        block(login, "s1")
        unreadable += login.worktreePath
        clock += grace
        block(search, "s2")
        record(search, "s2", AgentState.WORKING)

        assertEquals(clock + retry, pending.notifyDue())
        assertEquals(setOf("s1", "s2"), stored.map { it.sessionId }.toSet())
        assertTrue(notifier.shown.isEmpty())

        record(search, "s2", AgentState.BLOCKED)
        clock += grace
        pending.notifyDue()
        assertEquals(1, notifier.shown.size)
        assertEquals(listOf("s1"), stored.map { it.sessionId })
    }

    @Test
    fun `a session that still can't be read after the limit is removed without notifying`() = runTest {
        block(login, "s1")
        unreadable += login.worktreePath
        clock += grace + retryLimit - 1

        assertEquals(clock + retry, pending.notifyDue())
        clock += 1
        assertNull(pending.notifyDue())

        assertTrue(stored.isEmpty())
        assertTrue(notifier.shown.isEmpty())
    }
}
