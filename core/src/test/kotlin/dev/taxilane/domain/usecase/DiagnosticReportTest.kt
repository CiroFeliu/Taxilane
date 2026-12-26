package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.DiagnosticsLog
import dev.taxilane.domain.model.CommandLineToolState
import dev.taxilane.domain.model.ProviderToolProblem
import dev.taxilane.domain.model.ProviderToolId
import dev.taxilane.domain.model.MultirepoProblem
import dev.taxilane.domain.model.HostPathSource
import dev.taxilane.domain.model.AgentToolId
import dev.taxilane.domain.model.DiagnosticEntry
import dev.taxilane.domain.model.DiagnosticKind
import dev.taxilane.domain.model.CheckState
import dev.taxilane.domain.model.HerdrPlugin
import dev.taxilane.domain.model.HerdrPluginState
import dev.taxilane.domain.model.HerdrPluginStatus
import dev.taxilane.domain.model.HooksInstallState
import dev.taxilane.domain.model.Redactor
import dev.taxilane.domain.model.InstallationCheck
import dev.taxilane.domain.model.InstallationFinding
import dev.taxilane.domain.model.InstallationReport
import dev.taxilane.domain.model.LocalFileOrigin
import dev.taxilane.domain.model.UnavailableLocalFile
import dev.taxilane.domain.model.UnavailableReason
import kotlinx.coroutines.runBlocking
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DiagnosticReportTest {

    private class FakeLog(val entries: List<DiagnosticEntry> = emptyList()) : DiagnosticsLog {
        var requestedLimit = 0
        override fun record(entry: DiagnosticEntry) = Unit
        override fun recent(limit: Int): List<DiagnosticEntry> {
            requestedLimit = limit
            return entries.takeLast(limit)
        }
    }

    private val properties = mapOf(
        "os.name" to "TestOS",
        "os.version" to "1.2",
        "os.arch" to "arm64",
        "java.runtime.version" to "21.0.1",
    )

    @Test
    fun `holds the version, system information and recent entries`() = runBlocking {
        val log = FakeLog(
            listOf(DiagnosticEntry(Instant.parse("2026-01-01T00:00:00Z"), DiagnosticKind.FREEZE, "UI frozen for 5000 ms", "\tat app.Foo.bar(Foo.kt:1)")),
        )

        val report = DiagnosticReport("1.2.3", log, properties::get).build()

        assertTrue(report.contains("Version: 1.2.3"))
        assertTrue(report.contains("Operating system: TestOS 1.2"))
        assertTrue(report.contains("Architecture: arm64"))
        assertTrue(report.contains("Java runtime: 21.0.1"))
        assertTrue(report.contains("[FREEZE] UI frozen for 5000 ms"))
        assertTrue(report.contains("at app.Foo.bar(Foo.kt:1)"))
        assertEquals(50, log.requestedLimit)
        assertFalse(report.contains("Installation:"))
    }

    @Test
    fun `says nothing was recorded when the log is empty`() = runBlocking {
        val report = DiagnosticReport("1.2.3", FakeLog(), properties::get).build()

        assertTrue(report.contains("Version: 1.2.3"))
        assertTrue(report.endsWith("No errors were recorded."))
    }

    private val hooksCallMissingTaxilane = InstallationReport(
        listOf(
            InstallationCheck(CheckState.PASSED, InstallationFinding.Git("/usr/bin/git", "2.45.1", "2.29")),
            InstallationCheck(
                CheckState.FAILED,
                InstallationFinding.Hooks("/Users/jane/.claude/settings.json", HooksInstallState.INSTALLED, taxilane = CommandLineToolState.MISSING),
            ),
        ),
    )

    @Test
    fun `holds the installation check's results with their fixes, before the log`() = runBlocking {
        val report = DiagnosticReport("1.2.3", FakeLog(), properties::get, installation = { hooksCallMissingTaxilane }).build()

        val section = report.substringAfter("Installation:\n").substringBefore("\n\n")
        assertEquals(
            listOf(
                "ok    Git 2.45.1 (/usr/bin/git)",
                "fail  Claude Code hooks run 'taxilane', which isn't installed",
                "      fix: The hooks run 'taxilane'. Install the command from the desktop app's Preferences › Claude Code, or follow the installation guide",
            ),
            section.lines(),
        )
        assertTrue(report.endsWith("No errors were recorded."))
    }

    @Test
    fun `the installation section is redacted`() = runBlocking {
        val base = "/Users/jane/projects/main-repo"
        val missing = UnavailableLocalFile("local.properties", "$base/local.properties", LocalFileOrigin.PROJECT, UnavailableReason.Missing)
        val installation = InstallationReport(
            listOf(InstallationCheck(CheckState.FAILED, InstallationFinding.ProjectFiles("main-repo", base, false, 1, listOf(missing)))),
        )
        val redactor = Redactor("/Users/jane", "jane", { listOf("main-repo") }, { emptyList() }, { emptyList() })

        val report = DiagnosticReport("1.2.3", FakeLog(), properties::get, installation = { installation }, redact = redactor::redact).build()

        assertTrue(report.contains("Installation:"))
        assertFalse(report.contains("/Users/jane"))
        assertFalse(report.contains("jane"))
        assertFalse(report.contains("main-repo"))
    }

    @Test
    fun `the Herdr plugin's folder is hidden whole, even with spaces`() = runBlocking {
        val plugin = HerdrPlugin(HerdrPlugin.TAXILANE_PLUGIN_ID, enabled = true, sourceKind = "local", root = "/Volumes/Some Work/acme/herdr", warnings = listOf("manifest unavailable"))
        val installation = InstallationReport(
            listOf(
                InstallationCheck(CheckState.WARNING, InstallationFinding.HerdrPluginCheck(HerdrPluginStatus(HerdrPluginState.BROKEN, plugin))),
                InstallationCheck(CheckState.WARNING, InstallationFinding.HerdrPluginCheck(HerdrPluginStatus(HerdrPluginState.MISSING))),
            ),
        )
        val redactor = Redactor("/Users/jane", "jane", { emptyList() }, { emptyList() }, { emptyList() })

        val report = DiagnosticReport("1.2.3", FakeLog(), properties::get, installation = { installation }, redact = redactor::redact).build()

        assertTrue(report.contains("Taxilane's Herdr plugin in <path> is broken: manifest unavailable"), report)
    }

    @Test
    fun `every path of the installation check is hidden whole and the rest of its line stays`() = runBlocking {
        val folder = "/Volumes/This is Acme"
        fun tool(problem: ProviderToolProblem?, location: String? = null) =
            InstallationFinding.ProviderTool("api", ProviderToolId.GRADLE_JAVA, location, problem)
        fun file(reason: UnavailableReason) = UnavailableLocalFile("a.env", "$folder/a.env", LocalFileOrigin.PROJECT, reason)
        val findings = listOf(
            InstallationFinding.Git("$folder/git", "2.45.1", "2.29"),
            InstallationFinding.PathSource(HostPathSource.LOGIN_SHELL, "$folder/zsh"),
            InstallationFinding.TaxilaneCommand(CommandLineToolState.INSTALLED_NOT_ON_PATH, "$folder/bin/taxilane", "$folder/bin", false),
            InstallationFinding.Hooks("$folder/.claude/settings.json", HooksInstallState.OUTDATED, listOf("SessionStart", "Stop")),
            InstallationFinding.AgentTool(AgentToolId.HERDR, "$folder/herdr"),
            InstallationFinding.ProjectFiles("api", folder, false, 2, listOf(file(UnavailableReason.Missing), file(UnavailableReason.BrokenLink("/Volumes/Acme Old")))),
            tool(null, "$folder/java"),
            tool(ProviderToolProblem.NotFound(listOf("$folder/jdk", "ANDROID_HOME (/Volumes/Work is Acme)"))),
            tool(ProviderToolProblem.JavaHomeInvalid("$folder/jdk")),
            tool(ProviderToolProblem.JavaNotInstalled(listOf(17), listOf("$folder/jdk"))),
            tool(ProviderToolProblem.GradleJavaHomeInvalid("$folder/jdk", "$folder/gradle.properties")),
            tool(ProviderToolProblem.DaemonCriteriaUnreadable("$folder/daemon.properties")),
            tool(ProviderToolProblem.NoIosRuntime),
            InstallationFinding.NotificationHelper("$folder/helper", runnable = false),
            InstallationFinding.AndroidSkill(listOf("$folder/skills", "/Volumes/Acme Old")),
            InstallationFinding.MultirepoCheck(
                folder, "shop", listOf("api"), 1,
                listOf(
                    MultirepoProblem.InvalidDeclaration("$folder/multirepo.json", null),
                    MultirepoProblem.RepositoryMissing("web", "$folder/web"),
                    MultirepoProblem.GroupWorktreeMissing("feature/x", "api", "$folder/wt"),
                    MultirepoProblem.NotTrusted,
                ),
            ),
        )
        val redactor = Redactor("/Users/jane", "jane", { emptyList() }, { emptyList() }, { emptyList() })
        val installation = InstallationReport(findings.map { InstallationCheck(CheckState.WARNING, it) })

        val report = DiagnosticReport("1.2.3", FakeLog(), properties::get, installation = { installation }, redact = redactor::redact).build()

        assertFalse("Acme" in report || "Volumes" in report, report)
        listOf(
            "Claude Code hooks are out of date in <path> (SessionStart, Stop)",
            "taxilane is at <path>, but <path> isn't on the PATH",
            "fix: Add <path> to your PATH",
            "(looked in <path>, ANDROID_HOME (<path>))",
            "Point org.gradle.java.home in <path> at a JDK's folder (the one with bin/java), or remove it",
            "org.gradle.java.home is <path> in <path>, which has no bin/java",
        ).forEach { assertTrue(it in report, "$it\n$report") }
    }

    @Test
    fun `the reason a check couldn't run is redacted`() = runBlocking {
        val redactor = Redactor("/Users/jane", "jane", { emptyList() }, { emptyList() }, { emptyList() })

        val report = DiagnosticReport("1.2.3", FakeLog(), properties::get, { throw IllegalStateException("/Volumes/Acme Work/a is unreadable") }, redactor::redact).build()

        assertTrue("couldn't run: <path> is unreadable" in report, report)
    }

    @Test
    fun `a check that throws still gives a report`() = runBlocking {
        val report = DiagnosticReport("1.2.3", FakeLog(), properties::get, installation = { throw IllegalStateException("projects.json is unreadable") }).build()

        assertTrue(report.contains("Installation:\nThe installation check couldn't run: projects.json is unreadable"))
        assertTrue(report.endsWith("No errors were recorded."))
    }
    @Test
    fun `missing properties, entries without a stack trace and nameless errors still read`() = runBlocking {
        val log = FakeLog(listOf(DiagnosticEntry(Instant.parse("2026-01-01T00:00:00Z"), DiagnosticKind.FREEZE, "UI frozen", null)))
        val blank = mapOf("os.name" to " ")

        val report = DiagnosticReport("1.2.3", log, blank::get, installation = { throw IllegalStateException() }).build()

        assertTrue(report.contains("Operating system: unknown unknown"))
        assertTrue(report.contains("[FREEZE] UI frozen\n") || report.endsWith("[FREEZE] UI frozen"))
        assertTrue(report.contains("The installation check couldn't run: IllegalStateException"))
    }

    @Test
    fun `a path shown with its invisible characters escaped is hidden whole`() = runBlocking {
        val folder = "/Volumes/Th\u200Bis is Acme"
        val finding = InstallationFinding.MultirepoCheck(folder, "Th\u200Bis is Acme", listOf("api"), 1, listOf(MultirepoProblem.NotTrusted))
        val installation = InstallationReport(listOf(InstallationCheck(CheckState.WARNING, finding)))
        val redactor = Redactor("/Users/jane", "jane", { emptyList() }, { emptyList() }, { emptyList() })

        val report = DiagnosticReport("1.2.3", FakeLog(), properties::get, installation = { installation }, redact = redactor::redact).build()

        assertFalse("Acme" in report || "Volumes" in report, report)
        assertTrue("Multirepo <multirepo> (<path>): 1 problem" in report, report)
    }
}
