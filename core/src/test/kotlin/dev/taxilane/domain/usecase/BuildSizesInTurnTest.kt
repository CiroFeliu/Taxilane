package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeBuildTurnStore
import dev.taxilane.domain.FakeDeviceWaitQueue
import dev.taxilane.domain.FakeEnvironmentStateStore
import dev.taxilane.domain.FakeProcessLiveness
import dev.taxilane.domain.model.BuildSize
import dev.taxilane.domain.model.BuildSlot
import dev.taxilane.domain.model.BuildTurnError
import dev.taxilane.domain.model.BuildWait
import dev.taxilane.domain.model.ProcessIdentity
import dev.taxilane.domain.model.WaitQueueName
import dev.taxilane.domain.model.WaitTicket
import kotlinx.coroutines.test.runTest
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class BuildSizesInTurnTest {

    private fun worktree(id: String) = "/home/dev/projects/worktrees/$id"
    private fun admin(id: String) = "/home/dev/projects/main-repo/.git/worktrees/$id"

    private var now: Instant = Instant.parse("2026-01-05T14:00:00Z")
    private val store = FakeBuildTurnStore()
    private val queue = FakeDeviceWaitQueue()
    private var limit: Int? = 1
    private var whileWaiting: () -> Unit = {}
    private val ledger = BuildTurnLedger(
        store,
        FakeEnvironmentStateStore(),
        queue,
        FakeProcessLiveness(),
        adminDirectoryOf = { path -> admin(path.substringAfterLast('/')) },
        limit = { limit },
        clock = { now },
        sleep = { pause ->
            now += pause
            whileWaiting()
        },
    )
    private val acquire = AcquireBuildSlotUseCase(ledger)
    private val small = listOf("./gradlew", ":core:compileKotlin")
    private val full = listOf("./gradlew", "test")

    private fun running(id: String, size: BuildSize) {
        store.slots += BuildSlot(id, admin(id), worktree(id), "./gradlew", 0L, ProcessIdentity(2000, 1), size)
    }

    private fun waiter(id: String) = WaitTicket("ticket-$id", admin(id), worktree(id), ProcessIdentity(3000, 1), 0L, BuildSize.FULL.key)

    private suspend fun starts(id: String, command: List<String>): Boolean {
        val result = acquire(worktree(id), command, BuildWait(Duration.ofMinutes(1)))
        if (result.isFailure) assertIs<BuildTurnError.WaitTimedOut>(result.exceptionOrNull())
        return result.isSuccess
    }

    @Test
    fun `two small builds share a slot and a third waits`() = runTest {
        assertEquals(listOf(true, true, false), listOf("TASK-1", "TASK-2", "TASK-3").map { starts(it, small) })
        assertEquals(listOf(BuildSize.SMALL, BuildSize.SMALL), store.slots.map { it.size })
    }

    @Test
    fun `a small and a full build don't share a slot`() = runTest {
        running("TASK-1", BuildSize.FULL)
        assertEquals(false, starts("TASK-2", small))

        store.slots = emptyList()
        running("TASK-1", BuildSize.SMALL)
        assertEquals(false, starts("TASK-2", full))
    }

    @Test
    fun `one full and two small builds fill two slots`() = runTest {
        limit = 2

        assertEquals(listOf(true, true, true), listOf(full, small, small).map { starts("TASK-1", it) })

        assertEquals(listOf(false, false), listOf(small, full).map { starts("TASK-4", it) })
    }

    @Test
    fun `half a slot isn't enough for a full build`() = runTest {
        limit = 2
        running("TASK-1", BuildSize.FULL)
        running("TASK-2", BuildSize.SMALL)
        whileWaiting = { store.slots = store.slots.filterNot { it.id == "TASK-2" } }

        assertEquals(10, acquire(worktree("TASK-3"), full).getOrThrow().waitedSeconds)
    }

    @Test
    fun `a lowered limit lets nothing in until there is room`() = runTest {
        running("TASK-1", BuildSize.FULL)
        running("TASK-2", BuildSize.SMALL)

        assertEquals(false, starts("TASK-3", small))
    }

    @Test
    fun `with no limit sizes make nobody wait`() = runTest {
        limit = null
        running("TASK-1", BuildSize.FULL)

        assertEquals(listOf(true, true), listOf(full, small).map { starts("TASK-2", it) })
    }

    @Test
    fun `a small build waits behind a full one of any worktree`() = runTest {
        limit = 2
        running("TASK-1", BuildSize.SMALL)
        queue.write(WaitQueueName.BUILD, listOf(waiter("TASK-2")))

        assertEquals(false, starts("TASK-3", small))
        assertEquals(false, starts("TASK-2", small))
    }

    @Test
    fun `a waiter records its size`() = runTest {
        running("TASK-1", BuildSize.FULL)
        val requests = mutableListOf<String?>()
        whileWaiting = { requests += queue.read(WaitQueueName.BUILD).single().request }

        starts("TASK-2", small)
        starts("TASK-2", full)

        assertEquals(listOf<String?>("small", "full"), requests.distinct())
    }
}
