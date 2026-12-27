package dev.taxilane.cli

import dev.taxilane.domain.model.InstallChannel
import dev.taxilane.domain.model.LegacyLeftover
import dev.taxilane.domain.model.LegacyMigrationReport
import dev.taxilane.domain.model.RepositoryFile
import dev.taxilane.domain.model.UserFile
import dev.taxilane.domain.model.hasInvisibleCharacters
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LegacyTextTest {

    @Test
    fun `every leftover kind has its label and action`() {
        val leftovers = listOf(
            LegacyLeftover.UserFolder("/home/dev/.shogunai", alongsideCurrent = false),
            LegacyLeftover.UserFolder("/home/dev/.shogunai", alongsideCurrent = true),
            LegacyLeftover.MultirepoDeclaration("/home/dev/projects/.shogunai-multirepo.json"),
            LegacyLeftover.Hooks(UserFile("/home/dev/.claude/settings.json")),
            LegacyLeftover.Hooks(RepositoryFile("/home/dev/projects/main-repo/.claude/settings.json", "/home/dev/projects/main-repo")),
            LegacyLeftover.InitScript("/home/dev/.gradle/init.d/shogunai-ios-simulator.init.gradle.kts"),
            LegacyLeftover.Launcher("/usr/local/bin/shogun"),
            LegacyLeftover.HerdrPlugin,
            LegacyLeftover.MacApp("/Applications/ShogunAi.app"),
            LegacyLeftover.Package(InstallChannel.LEGACY_HOMEBREW, "brew update && brew trust --cask cirofeliu/taxilane/taxilane && brew upgrade --cask shogunai"),
            LegacyLeftover.Package(InstallChannel.LEGACY_SCOOP, "scoop uninstall shogunai; scoop install taxilane"),
            LegacyLeftover.Package(InstallChannel.LEGACY_WINGET, "winget install CiroFeliu.Taxilane"),
        )

        assertEquals(
            listOf(
                "ShogunAi leftovers:",
                "- /home/dev/.shogunai: moved to ~/.taxilane",
                "- /home/dev/.shogunai: deleted, because ~/.taxilane already exists",
                "- /home/dev/projects/.shogunai-multirepo.json: renamed to .taxilane-multirepo.json",
                "- ShogunAi hooks in /home/dev/.claude/settings.json: replaced by taxilane hook commands and brought up to date",
                "- ShogunAi hooks in /home/dev/projects/main-repo/.claude/settings.json: replaced by taxilane hook commands and brought up to date",
                "- /home/dev/.gradle/init.d/shogunai-ios-simulator.init.gradle.kts: replaced by its Taxilane name",
                "- the shogun command at /usr/local/bin/shogun: replaced by taxilane and the transition shogun command",
                "- the shogunai.worktrees Herdr plugin: replaced by taxilane.worktrees",
                "- /Applications/ShogunAi.app: moved to the Trash",
                "- the installation from the shogunai Homebrew cask: run it yourself: brew update && brew trust --cask cirofeliu/taxilane/taxilane && brew upgrade --cask shogunai",
                "- the installation from Scoop's shogunai manifest: run it yourself: scoop uninstall shogunai; scoop install taxilane",
                "- the installation from winget's CiroFeliu.ShogunAi: run it yourself: winget install CiroFeliu.Taxilane",
            ),
            LegacyText.plan(leftovers),
        )
        val kinds = LegacyText.json(leftovers, null)["leftovers"].toString()
        listOf("user-folder", "multirepo-declaration", "user-hooks", "repository-hooks", "init-script", "launcher", "herdr-plugin", "mac-app", "package")
            .forEach { assertTrue("\"$it\"" in kinds, it) }
    }

    @Test
    fun `the report names the other projects still to migrate`() {
        val left = LegacyLeftover.MacApp("/Applications/ShogunAi.app")
        val report = LegacyMigrationReport(emptyList(), emptyList(), listOf(left), listOf("/home/dev/projects/other-repo"), emptyList(), emptyList())

        assertEquals(
            listOf(
                "Left: /Applications/ShogunAi.app: moved to the Trash",
                "Run 'taxilane migrate' in these projects too: /home/dev/projects/other-repo.",
            ),
            LegacyText.report(report),
        )
    }

    @Test
    fun `a failure with nothing left doesn't call the migration complete`() {
        val failure = dev.taxilane.domain.model.LegacyMigrationFailure(LegacyLeftover.HerdrPlugin, "denied")
        val report = LegacyMigrationReport(emptyList(), listOf(failure), emptyList(), emptyList(), emptyList(), emptyList())

        assertEquals(listOf("Failed: the shogunai.worktrees Herdr plugin: denied"), LegacyText.report(report))
    }

    @Test
    fun `the report names the changed files and the removed ones to commit`() {
        val config = LegacyLeftover.RepositoryConfig("/home/dev/projects/main-repo/.shogunai.json")
        val changed = listOf("/home/dev/projects/main-repo/.taxilane.json", "/home/dev/projects/main-repo/.claude/settings.json")
        val removed = listOf("/home/dev/projects/main-repo/.shogunai.json")

        val report = LegacyMigrationReport(listOf(config), emptyList(), emptyList(), emptyList(), changed, removed)

        assertEquals(
            "Commit /home/dev/projects/main-repo/.taxilane.json, /home/dev/projects/main-repo/.claude/settings.json and the removal of /home/dev/projects/main-repo/.shogunai.json.",
            LegacyText.report(report)[1],
        )
        val json = LegacyText.json(listOf(config), report)
        assertEquals("[\"${changed[0]}\",\"${changed[1]}\"]", json["changedFiles"].toString())
        assertEquals("[\"/home/dev/projects/main-repo/.shogunai.json\"]", json["removedFiles"].toString())
        assertEquals("[\"/home/dev/projects/main-repo/.shogunai.json\"]", json["renamedFiles"].toString())
    }

    @Test
    fun `only removed or only changed files are named on their own`() {
        val onlyRemoved = LegacyMigrationReport(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), listOf("/r/.shogunai.json"))
        val onlyChanged = LegacyMigrationReport(emptyList(), emptyList(), emptyList(), emptyList(), listOf("/r/.claude/settings.json"), emptyList())

        assertEquals("Commit the removal of /r/.shogunai.json.", LegacyText.report(onlyRemoved).first())
        assertEquals("Commit /r/.claude/settings.json.", LegacyText.report(onlyChanged).first())
    }

    @Test
    fun `the report asks to restart the terminal only when the launcher replacement needs it`() {
        val launcher = LegacyLeftover.Launcher("C:\\Users\\dev\\.shogunai\\bin")
        val restart = LegacyMigrationReport(listOf(launcher), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), restartNeeded = true)
        val noRestart = restart.copy(restartNeeded = false)

        assertEquals(LegacyText.RESTART, LegacyText.report(restart)[1])
        assertEquals("true", LegacyText.json(listOf(launcher), restart)["restartNeeded"].toString())
        assertFalse(LegacyText.RESTART in LegacyText.report(noRestart))
        assertEquals("false", LegacyText.json(listOf(launcher), noRestart)["restartNeeded"].toString())
        assertEquals("false", LegacyText.json(listOf(launcher), null)["restartNeeded"].toString())
    }

    @Test
    fun `the texts escape a multirepo's declaration and the json output keeps it exact`() {
        val path = "/projects/pro\u202Educt/.shogunai-multirepo.json"
        val leftover = LegacyLeftover.MultirepoDeclaration(path)
        val report = LegacyMigrationReport(listOf(leftover), emptyList(), emptyList(), emptyList(), listOf(path), listOf(path))
        val texts = LegacyText.plan(listOf(leftover)) + LegacyText.report(report) + LegacyText.notice(listOf(leftover)) + LegacyText.agentLine(listOf(leftover))

        assertTrue("- /projects/pro\\u202educt/.shogunai-multirepo.json: renamed to .taxilane-multirepo.json" in texts, texts.toString())
        assertTrue(texts.none(::hasInvisibleCharacters), texts.toString())
        assertTrue("\"label\":\"$path\"" in LegacyText.json(listOf(leftover), null).toString())
    }
}
