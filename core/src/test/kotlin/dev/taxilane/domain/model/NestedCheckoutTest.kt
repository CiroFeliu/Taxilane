package dev.taxilane.domain.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NestedCheckoutTest {

    private val root = "/home/dev/projects/main-repo"
    private val isRoot = { folder: String -> folder == root }

    @Test
    fun `a subfolder without a git entry on the way has no checkout between`() {
        assertFalse(hasCheckoutBetween("$root/app/src", isRoot) { false })
    }

    @Test
    fun `the folder's own git entry counts`() {
        assertTrue(hasCheckoutBetween("$root/.claude/worktrees/x", isRoot) { it == "$root/.claude/worktrees/x" })
    }

    @Test
    fun `a git entry in a folder on the way counts`() {
        assertTrue(hasCheckoutBetween("$root/vendor/library/src", isRoot) { it == "$root/vendor/library" })
    }

    @Test
    fun `the root's own git entry doesn't count`() {
        assertFalse(hasCheckoutBetween("$root/app", isRoot) { it == root })
        assertFalse(hasCheckoutBetween(root, isRoot) { true })
    }

    @Test
    fun `backslashes are read as separators`() {
        assertTrue(hasCheckoutBetween("C:\\projects\\main-repo\\nested\\src", { it == "C:/projects/main-repo" }) { it == "C:/projects/main-repo/nested" })
    }

    @Test
    fun `a folder outside the root ends at the top without looping`() {
        val visited = mutableListOf<String>()

        assertFalse(hasCheckoutBetween("/elsewhere/app", isRoot) { visited.add(it).let { false } })
        assertTrue(visited == listOf("/elsewhere/app", "/elsewhere"))
    }
}
