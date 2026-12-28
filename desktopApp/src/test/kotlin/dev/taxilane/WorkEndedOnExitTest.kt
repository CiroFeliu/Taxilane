package dev.taxilane

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WorkEndedOnExitTest {

    private lateinit var exit: Thread
    private val work = WorkEndedOnExit { exit = it }

    @Test
    fun `exiting ends the work in progress and waits for it to clean up`() = runBlocking {
        val started = CountDownLatch(1)
        var cleanedUp = false
        val running = async(Executors.newSingleThreadExecutor { Thread(it).apply { isDaemon = true } }.asCoroutineDispatcher()) {
            runCatching {
                work.run {
                    try {
                        started.countDown()
                        awaitCancellation()
                    } finally {
                        withContext(NonCancellable) { delay(50) }
                        cleanedUp = true
                    }
                }
            }
        }
        assertTrue(started.await(5, TimeUnit.SECONDS))

        exit.start()
        exit.join()

        assertTrue(cleanedUp)
        assertTrue(running.await().isFailure)
    }

    @Test
    fun `finished work returns its result and exiting has nothing to wait for`() = runBlocking {
        assertEquals(42, work.run { 42 })

        exit.start()
        exit.join(1_000)

        assertTrue(!exit.isAlive)
    }
}
