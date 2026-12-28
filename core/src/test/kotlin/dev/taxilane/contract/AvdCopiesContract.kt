package dev.taxilane.contract

import dev.taxilane.domain.io.AndroidSdk
import dev.taxilane.domain.model.OwnedAvd
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

abstract class AvdCopiesContract {

    abstract val sdk: AndroidSdk

    abstract val worktreesFolder: String

    abstract suspend fun copyWithoutRecord(base: String, repositoryPath: String, worktreePath: String): String

    private val repository = "/home/dev/projects/main-repo"
    private val task get() = "$worktreesFolder/TASK-1"
    private val other get() = "$worktreesFolder/TASK-2"

    @Test
    fun `each worktree gets one copy of an AVD and keeps it`() = runTest {
        val copy = sdk.cloneAvd(BASE, repository, task)

        assertEquals(copy, sdk.cloneAvd(BASE, repository, task))
        assertNotEquals(copy, sdk.cloneAvd(BASE, repository, other))
        assertEquals(listOf(copy), sdk.worktreeAvds(task))
    }

    @Test
    fun `worktrees with the same folder name have different copies`() = runTest {
        assertNotEquals(sdk.cloneAvd(BASE, repository, task), sdk.cloneAvd(BASE, repository, "/home/dev/elsewhere/TASK-1"))
    }

    @Test
    fun `a copy is owned by the repository and the worktree it was made for`() = runTest {
        val copy = sdk.cloneAvd(BASE, repository, task)
        sdk.cloneAvd(BASE, "/home/dev/projects/api", other)

        assertEquals(listOf(OwnedAvd(copy, task)), sdk.ownedAvds(repository, listOf(worktreesFolder)))
        assertEquals(listOf(OwnedAvd(copy, task)), sdk.ownedAvds(repository, emptyList()))
    }

    @Test
    fun `a copy without a record is owned only through its worktrees folder`() = runTest {
        val copy = copyWithoutRecord(BASE, repository, task)

        assertEquals(listOf(OwnedAvd(copy, task)), sdk.ownedAvds(repository, listOf(worktreesFolder)))
        assertEquals(emptyList(), sdk.ownedAvds(repository, emptyList()))
    }

    @Test
    fun `a deleted copy is gone and the others stay`() = runTest {
        val copy = sdk.cloneAvd(BASE, repository, task)
        val kept = sdk.cloneAvd(BASE, repository, other)

        sdk.deleteAvd(copy)

        assertEquals(emptyList(), sdk.worktreeAvds(task))
        assertEquals(listOf(OwnedAvd(kept, other)), sdk.ownedAvds(repository, listOf(worktreesFolder)))
    }

    protected companion object {
        const val BASE = "Pixel_8_API_35"
    }
}
