package dev.taxilane.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals

class SharedFilesTest {

    private val task1 = OverlapWorktree("/home/dev/projects/TASK-1", "feature/TASK-1", "develop")
    private val task2 = OverlapWorktree("/home/dev/projects/TASK-2", "feature/TASK-2", "develop")
    private val task3 = OverlapWorktree("/home/dev/projects/TASK-3", "feature/TASK-3", "epic/redesign")
    private val detached = OverlapWorktree("/home/dev/projects/detached", null, "develop")

    private fun file(path: String, vararg pairs: OverlapPair) =
        OverlappingFile(path, pairs.flatMap { listOf(it.first, it.second) }.distinct(), pairs.toList())

    private fun shared(vararg files: OverlappingFile) = WorktreeOverlap(files.toList(), emptyList()).sharedByWorktree()

    @Test
    fun `nothing is shared without overlapping files`() {
        assertEquals(emptyMap(), shared())
    }

    @Test
    fun `both worktrees of a pair share its files, the conflicting ones first and then by path`() {
        val shared = shared(
            file("README.md", OverlapPair(task1, task2, MergeForecast.Clean)),
            file("CHANGELOG.md", OverlapPair(task1, task2, MergeForecast.MergeDriver("union"))),
            file("core/Engine.kt", OverlapPair(task1, task2, MergeForecast.Conflict)),
        )

        val files = listOf(
            SharedFile("core/Engine.kt", MergeForecast.Conflict),
            SharedFile("CHANGELOG.md", MergeForecast.MergeDriver("union")),
            SharedFile("README.md", MergeForecast.Clean),
        )
        assertEquals(
            mapOf(task1.path to listOf(SharedWithWorktree(task2, files)), task2.path to listOf(SharedWithWorktree(task1, files))),
            shared,
        )
    }

    @Test
    fun `each worktree gets the answer of its own pairs, with the conflicting worktree first`() {
        val shared = shared(
            file(
                "core/Engine.kt",
                OverlapPair(task1, task2, MergeForecast.Clean),
                OverlapPair(task1, task3, MergeForecast.Clean),
                OverlapPair(task2, task3, MergeForecast.Conflict),
            ),
        )

        val clean = listOf(SharedFile("core/Engine.kt", MergeForecast.Clean))
        val conflict = listOf(SharedFile("core/Engine.kt", MergeForecast.Conflict))
        assertEquals(listOf(SharedWithWorktree(task2, clean), SharedWithWorktree(task3, clean)), shared[task1.path])
        assertEquals(listOf(SharedWithWorktree(task3, conflict), SharedWithWorktree(task1, clean)), shared[task2.path])
        assertEquals(listOf(SharedWithWorktree(task2, conflict), SharedWithWorktree(task1, clean)), shared[task3.path])
    }

    @Test
    fun `a detached worktree is ordered by its path`() {
        val shared = shared(
            file("a.kt", OverlapPair(task1, task2, MergeForecast.Clean), OverlapPair(task1, detached, MergeForecast.Clean)),
        )

        assertEquals(listOf(detached, task2), shared.getValue(task1.path).map { it.other })
    }
}
