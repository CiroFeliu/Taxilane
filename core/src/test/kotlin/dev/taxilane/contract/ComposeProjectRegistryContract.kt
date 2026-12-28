package dev.taxilane.contract

import dev.taxilane.domain.io.ComposeProjectRegistry
import dev.taxilane.domain.io.ComposeRegistryEntry
import kotlin.test.Test
import kotlin.test.assertEquals

abstract class ComposeProjectRegistryContract {

    abstract val registry: ComposeProjectRegistry

    abstract fun repository(name: String): String

    private val first = ComposeRegistryEntry("shared-stack", "/worktrees/TASK-1")
    private val second = ComposeRegistryEntry("shared-stack", "/worktrees/TASK-2")
    private val own = ComposeRegistryEntry("main-repo-task-2", "/worktrees/TASK-2")

    @Test
    fun `nothing is recorded before the first record`() {
        assertEquals(emptyList(), registry.entries(repository("main-repo")))
    }

    @Test
    fun `an entry recorded twice is held once`() {
        val repository = repository("main-repo")

        registry.record(repository, first)
        registry.record(repository, first)

        assertEquals(listOf(first), registry.entries(repository))
    }

    @Test
    fun `a project recorded by several worktrees is held for each of them`() {
        val repository = repository("main-repo")

        registry.record(repository, first)
        registry.record(repository, second)

        assertEquals(listOf(first, second), registry.entries(repository))
    }

    @Test
    fun `forgetting one worktree's entry keeps the project's other worktrees and its other projects`() {
        val repository = repository("main-repo")
        listOf(first, second, own).forEach { registry.record(repository, it) }

        registry.forget(repository, setOf(second))

        assertEquals(listOf(first, own), registry.entries(repository))
    }

    @Test
    fun `forgetting nothing, an unknown entry or in an unknown repository changes nothing`() {
        val repository = repository("main-repo")
        registry.record(repository, first)

        registry.forget(repository, emptySet())
        registry.forget(repository, setOf(own))
        registry.forget(repository("other"), setOf(first))

        assertEquals(listOf(first), registry.entries(repository))
    }

    @Test
    fun `dropping a project drops it for every worktree`() {
        val repository = repository("main-repo")
        listOf(first, second, own).forEach { registry.record(repository, it) }

        registry.drop(repository, setOf("shared-stack"))

        assertEquals(listOf(own), registry.entries(repository))
    }

    @Test
    fun `entries are held per repository and other repositories' projects are recorded elsewhere`() {
        val repository = repository("main-repo")
        val other = repository("other")
        registry.record(repository, first)
        registry.record(other, own)

        assertEquals(listOf(own), registry.entries(other))
        assertEquals(setOf("main-repo-task-2"), registry.recordedElsewhere(repository))
        assertEquals(setOf("shared-stack"), registry.recordedElsewhere(other))
    }

    @Test
    fun `releasing forgets only the entries of projects another repository records and says which those are`() {
        val repository = repository("main-repo")
        val other = repository("other")
        listOf(first, own).forEach { registry.record(repository, it) }
        registry.record(other, second)

        val elsewhere = registry.release(repository, setOf(first, own))

        assertEquals(setOf("shared-stack"), elsewhere)
        assertEquals(listOf(own), registry.entries(repository))
        assertEquals(listOf(second), registry.entries(other))
    }

    @Test
    fun `of two repositories that release the same project, the second finds it recorded nowhere else and keeps its entry`() {
        val repository = repository("main-repo")
        val other = repository("other")
        registry.record(repository, first)
        registry.record(other, second)

        assertEquals(setOf("shared-stack"), registry.release(repository, setOf(first)))
        assertEquals(emptySet(), registry.release(other, setOf(second)))

        assertEquals(emptyList(), registry.entries(repository))
        assertEquals(listOf(second), registry.entries(other))
    }
}
