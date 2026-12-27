package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeKmpTestWiring
import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.model.InstallChannel
import dev.taxilane.domain.model.LegacyLeftover
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LinkedLegacyHooksMigrationTest {

    private val repository = "/home/dev/projects/main-repo"
    private val settings = ClaudeCodeHooks.projectSettings(repository)
    private val legacy = """{"hooks":{"Stop":[{"hooks":[{"type":"command","command":"shogun hook stop"}]}]}}"""
    private val files = InMemoryFileManager().apply { createDirectory("$repository/.git") }
    private val hooks = ClaudeCodeHooks(files)
    private val locations = LegacyLocations("/home/dev", "/home/dev/.gradle", "/home/dev/.claude/settings.json", emptyList())
    private val detect = DetectLegacyLeftoversUseCase(locations, files, hooks, { null }, { false }, { InstallChannel.HOMEBREW })
    private val migrate = MigrateLegacyLeftoversUseCase(
        detect,
        files,
        hooks,
        FakeKmpTestWiring(),
        LegacyMigrationSteps(
            moveUserFolder = { error("not expected") },
            replaceHerdrPlugin = { Result.success(false) },
            replaceLauncher = { error("not expected") },
            moveToTrash = {},
            registeredRepositories = { emptyList() },
            knownMultirepoFolders = { emptyList() },
            legacyAppRunning = { false },
        ),
    )

    @Test
    fun `the file to commit is the one the repository's link ends in`() = runTest {
        files.writeText("$repository/config/claude.json", legacy)
        files.createSymbolicLink("../config/claude.json", settings.path)

        val report = migrate(repository)

        assertEquals(emptyList(), report.failed)
        assertEquals(listOf("$repository/config/claude.json"), report.changedFiles)
        assertTrue(files.isSymbolicLink(settings.path))
    }

    @Test
    fun `hooks a link takes outside the repository fail and the rest is migrated`() = runTest {
        files.writeText("/home/dev/dotfiles/claude.json", legacy)
        files.createSymbolicLink("/home/dev/dotfiles/claude.json", settings.path)
        files.writeText("$repository/.shogunai.json", "{}")

        val report = migrate(repository)

        assertEquals(listOf<LegacyLeftover>(LegacyLeftover.Hooks(settings)), report.failed.map { it.leftover })
        assertTrue(LegacyLeftover.Hooks(settings).inRepository)
        assertTrue("/home/dev/dotfiles/claude.json" in report.failed.single().reason)
        assertEquals(listOf("$repository/.taxilane.json"), report.changedFiles)
        assertEquals(legacy, files.readText("/home/dev/dotfiles/claude.json"))
        assertFalse(files.exists("$repository/.shogunai.json"))
    }

    @Test
    fun `settings of a versioned home that lead outside it are migrated and not listed to commit`() = runTest {
        files.createDirectory("/home/dev/.git")
        files.writeText("/volumes/work/settings.json", legacy)
        files.createSymbolicLink("/volumes/work/settings.json", "/home/dev/.claude/settings.json")

        val report = migrate("/home/dev")

        assertEquals(emptyList(), report.failed)
        assertEquals(emptyList(), report.changedFiles)
        assertFalse(hooks.hasLegacyHooks("/volumes/work/settings.json"))
    }
}
