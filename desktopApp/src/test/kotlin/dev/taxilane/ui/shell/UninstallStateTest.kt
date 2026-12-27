package dev.taxilane.ui.shell

import dev.taxilane.domain.usecase.UninstallItem
import dev.taxilane.domain.usecase.UninstallItemKind
import dev.taxilane.domain.usecase.UninstallOutcome
import dev.taxilane.domain.usecase.UninstallPreview
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UninstallStateTest {

    private val hooks = UninstallItem(UninstallItemKind.CLAUDE_HOOKS, "/home/dev/.claude/settings.json")
    private val folder = UninstallItem(UninstallItemKind.TAXILANE_FOLDER, "/home/dev/.taxilane")
    private val events = mutableListOf<String>()
    private val applied = mutableListOf<List<UninstallItem>>()

    private fun state(failing: Set<UninstallItem> = emptySet()) = UninstallState(
        UninstallActions(
            preview = { UninstallPreview(listOf(hooks, folder)) },
            apply = { items ->
                events += "apply"
                applied += items
                items.map { UninstallOutcome(it, if (it in failing) "isn't valid" else null) }
            },
            releaseLock = { events += "release" },
            acquireLock = { events += "acquire" },
            exit = { events += "exit" },
        ),
    )

    @Test
    fun `requesting shows the preview`() = runBlocking {
        val state = state()

        state.request()

        assertEquals(listOf(hooks, folder), state.pending?.items)
    }

    @Test
    fun `cancelling removes nothing`() = runBlocking {
        val state = state()
        state.request()

        state.cancel()

        assertNull(state.pending)
        assertTrue(applied.isEmpty())
        assertTrue(events.isEmpty())
    }

    @Test
    fun `confirming releases the lock, removes everything and exits`() = runBlocking {
        val state = state()
        state.request()

        state.confirm()

        assertEquals(listOf("release", "apply", "exit"), events)
        assertEquals(listOf(listOf(hooks, folder)), applied)
    }

    @Test
    fun `a failure takes the lock back, stays open and shows the failed items`() = runBlocking {
        val state = state(failing = setOf(hooks))
        state.request()

        state.confirm()

        assertEquals(listOf("release", "apply", "acquire"), events)
        assertEquals(listOf(UninstallOutcome(hooks, "isn't valid")), state.failures)
        assertNull(state.pending)
        assertFalse(state.working)

        state.dismissFailures()

        assertTrue(state.failures.isEmpty())
    }

    @Test
    fun `requesting again clears earlier failures`() = runBlocking {
        val state = state(failing = setOf(hooks))
        state.request()
        state.confirm()

        state.request()

        assertTrue(state.failures.isEmpty())
    }

    @Test
    fun `confirming without a preview does nothing`() = runBlocking {
        state().confirm()

        assertTrue(events.isEmpty())
    }

    @Test
    fun `cancelling while removing is ignored`() = runBlocking {
        lateinit var state: UninstallState
        state = UninstallState(
            UninstallActions(
                preview = { UninstallPreview(listOf(hooks)) },
                apply = { items ->
                    state.cancel()
                    assertTrue(state.working)
                    assertEquals(listOf(hooks), state.pending?.items)
                    items.map { UninstallOutcome(it, "isn't valid") }
                },
                releaseLock = {},
                acquireLock = {},
                exit = {},
            ),
        )
        state.request()

        state.confirm()

        assertEquals(1, state.failures.size)
    }

    @Test
    fun `a removal cancelled halfway takes the lock back`() = runBlocking {
        val state = UninstallState(
            UninstallActions(
                preview = { UninstallPreview(listOf(hooks)) },
                apply = { throw CancellationException("window closed") },
                releaseLock = { events += "release" },
                acquireLock = { events += "acquire" },
                exit = { events += "exit" },
            ),
        )
        state.request()

        assertFailsWith<CancellationException> { state.confirm() }

        assertEquals(listOf("release", "acquire"), events)
        assertFalse(state.working)
    }

    @Test
    fun `a preview that fails is shown instead of the dialog`() = runBlocking {
        val state = UninstallState(
            UninstallActions(
                preview = { throw java.io.IOException("herdr failed") },
                apply = { emptyList() },
                releaseLock = {},
                acquireLock = {},
                exit = {},
            ),
        )

        state.request()

        assertNull(state.pending)
        assertEquals("herdr failed", state.previewError?.message)
        state.dismissPreviewError()
        assertNull(state.previewError)
    }

    @Test
    fun `an error while removing takes the lock back and is thrown`() {
        val failing = UninstallState(
            UninstallActions(
                preview = { UninstallPreview(listOf(hooks)) },
                apply = { error("unexpected") },
                releaseLock = { events += "release" },
                acquireLock = { events += "acquire" },
                exit = { events += "exit" },
            ),
        )

        assertFailsWith<IllegalStateException> {
            runBlocking {
                failing.request()
                failing.confirm()
            }
        }

        assertEquals(listOf("release", "acquire"), events)
        assertFalse(failing.working)
    }
}
