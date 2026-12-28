package dev.taxilane.domain.usecase

import dev.taxilane.domain.InMemoryFileManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HerdrWatchClaimsTest {

    private val folder = "/home/dev/.taxilane/herdr-watches"
    private val pane = "session/1"
    private val files = InMemoryFileManager()
    private val claims = HerdrWatchClaims(files, folder)

    @Test
    fun `a session nobody watches has no newer watch`() {
        assertFalse(claims.hasNewer(pane, 42))
    }

    @Test
    fun `a claim is seen as newer by the watches before it only`() {
        assertTrue(claims.claim(pane, 50_000))

        assertEquals("50000", files.readText("$folder/session_1"))
        assertTrue(claims.hasNewer(pane, 42))
        assertFalse(claims.hasNewer(pane, 50_000))
        assertFalse(claims.hasNewer(pane, 60_000))
        assertFalse(claims.hasNewer("session-2", 42))
    }

    @Test
    fun `an older claim doesn't replace a newer one`() {
        claims.claim(pane, 50_000)

        assertFalse(claims.claim(pane, 42))

        assertEquals("50000", files.readText("$folder/session_1"))
    }

    @Test
    fun `only the watch that holds the claim releases it`() {
        claims.claim(pane, 50_000)

        assertFalse(claims.release(pane, 42))
        assertEquals("50000", files.readText("$folder/session_1"))
        assertTrue(claims.release(pane, 50_000))
        assertEquals(null, files.readText("$folder/session_1"))
        assertFalse(claims.release(pane, 50_000))
    }

    @Test
    fun `a file that can't be read, written or understood counts as no newer watch`() {
        files.writeText("$folder/session_1", "not a number")
        assertFalse(claims.hasNewer(pane, 42))

        files.writeText("$folder/session_1", "50000")
        files.unreadable += "$folder/session_1"
        assertFalse(claims.hasNewer(pane, 42))

        files.failWrites = true
        assertFalse(claims.claim(pane, 60_000))
    }
}
