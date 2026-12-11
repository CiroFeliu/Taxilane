package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeEnvironmentStateStore
import dev.taxilane.domain.FakeGradleDaemonSource.Companion.gradleDaemon
import dev.taxilane.domain.FakeGradleDaemonSource.Companion.kotlinDaemon
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.model.DaemonKind
import dev.taxilane.domain.model.DaemonState
import dev.taxilane.domain.model.GradleClient
import dev.taxilane.domain.model.HoldingBuild
import dev.taxilane.domain.model.PoolHolderState
import kotlinx.coroutines.test.runTest
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GradlePoolKotlinAndHeldTest {

    private val git = FakeShellCommandExecutor()
    private val harness = PoolHarness(git, FakeRepositoryProvisioningSource(), FakeEnvironmentStateStore())
    private val idleSince10 = DaemonState.Idle(Instant.parse("2026-01-01T10:00:00Z"))

    private fun held(pid: Long, sessionEnded: Boolean) =
        gradleDaemon(pid, DaemonState.Held(sessionEnded)).copy(
            holder = HoldingBuild("/home/dev/projects/main-repo", null, GradleClient(pid * 10, listOf(":desktopApp:hotMcpServer"), orphaned = sessionEnded)),
        )

    @Test
    fun `held daemons are held holders and kotlin daemons are idle while no build runs`() = runTest {
        harness.daemons.daemons = listOf(held(1, sessionEnded = false), kotlinDaemon(2))

        val usage = harness.readPool.gradleDaemons(null)

        assertEquals(listOf(PoolHolderState.HELD, PoolHolderState.IDLE), usage.holders.map { it.state })
        assertEquals(listOf(DaemonKind.GRADLE, DaemonKind.KOTLIN), usage.holders.map { it.daemonKind })
        assertEquals(listOf(false, true), usage.holders.map { it.idle })
    }

    @Test
    fun `a pool without daemons has no memory total`() = runTest {
        assertNull(harness.readPool.gradleDaemons(null).memoryBytes)
    }

    @Test
    fun `trimming stops a held daemon whose session ended before idle ones`() = runTest {
        harness.limit(gradleDaemons = 2)
        harness.daemons.daemons = listOf(gradleDaemon(1, DaemonState.Busy), gradleDaemon(2, idleSince10), held(3, sessionEnded = true))

        val trim = harness.trim(null).getOrThrow()

        assertEquals(listOf(3L), trim.stopped.map { it.pid })
        assertTrue(git.executed("kill", "30"))
    }

    @Test
    fun `trimming stops an idle kotlin daemon while only held daemons run`() = runTest {
        harness.limit(gradleDaemons = 2)
        harness.daemons.daemons = listOf(held(1, sessionEnded = false), held(2, sessionEnded = false), kotlinDaemon(3))

        val trim = harness.trim(null).getOrThrow()

        assertEquals(listOf(3L), trim.stopped.map { it.pid })
        assertEquals(2, trim.remaining)
    }

    @Test
    fun `trimming keeps the kotlin daemon during a build and stops the idle gradle daemon`() = runTest {
        harness.limit(gradleDaemons = 2)
        harness.daemons.daemons = listOf(gradleDaemon(1, DaemonState.Busy), gradleDaemon(2, idleSince10), kotlinDaemon(3))

        val trim = harness.trim(null).getOrThrow()

        assertEquals(listOf(2L), trim.stopped.map { it.pid })
    }

    @Test
    fun `held daemons with an open session are never trimmed`() = runTest {
        harness.limit(gradleDaemons = 1)
        harness.daemons.daemons = listOf(held(1, sessionEnded = false), held(2, sessionEnded = false))

        val trim = harness.trim(null).getOrThrow()

        assertTrue(trim.stopped.isEmpty())
        assertEquals(2, trim.remaining)
    }

    @Test
    fun `trimming stops a held daemon whose session ended even within the limit or without one`() = runTest {
        harness.daemons.daemons = listOf(gradleDaemon(1, idleSince10), held(2, sessionEnded = true))

        harness.limit(gradleDaemons = 5)
        assertEquals(listOf(2L), harness.trim(null).getOrThrow().stopped.map { it.pid })
        harness.limit(gradleDaemons = null)
        assertEquals(listOf(2L), harness.trim(null).getOrThrow().stopped.map { it.pid })
    }
}
