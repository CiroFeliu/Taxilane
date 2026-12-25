package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.HerdrPlugin
import dev.taxilane.domain.model.HerdrPluginState
import dev.taxilane.domain.model.HerdrPluginStatus
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.InstallationFinding
import dev.taxilane.domain.model.JavaSource
import dev.taxilane.domain.model.MultirepoProblem
import dev.taxilane.domain.model.ProviderToolId
import dev.taxilane.domain.model.ProviderToolProblem
import kotlin.test.Test
import kotlin.test.assertEquals

class InstallationFindingPathsTest {

    @Test
    fun `the Herdr plugin's folder is a path when there is one`() {
        fun paths(plugin: HerdrPlugin?) = InstallationFinding.HerdrPluginCheck(HerdrPluginStatus(HerdrPluginState.BROKEN, plugin)).paths()
        val plugin = HerdrPlugin(HerdrPlugin.TAXILANE_PLUGIN_ID, enabled = true, sourceKind = "local", root = "/x/herdr")

        assertEquals(listOf("/x/herdr"), paths(plugin))
        assertEquals(emptyList(), paths(plugin.copy(root = null)))
        assertEquals(emptyList(), paths(null))
    }

    @Test
    fun `a labelled search place gives only its path`() {
        val searched = listOf("ANDROID_HOME (/x/This is Acme)", "/x/Acme (old)", "C:\\Acme (old)")

        assertEquals(listOf("/x/This is Acme", "/x/Acme (old)", "C:\\Acme (old)"), tool(ProviderToolProblem.NotFound(searched)).paths())
    }

    @Test
    fun `a multirepo declaration that can't be read gives its path`() {
        val problems = listOf(MultirepoProblem.ReadFailed("/x/My shop/.taxilane-multirepo.json", "permission denied"))

        assertEquals(
            listOf("/x/My shop/.taxilane-multirepo.json", "/x/My shop"),
            InstallationFinding.MultirepoCheck("/x/My shop", "shop", listOf("api"), 0, problems).paths(),
        )
    }

    @Test
    fun `problems without a path of their own add none`() {
        listOf(
            ProviderToolProblem.Unusable("broken"),
            ProviderToolProblem.NeedsMacOs,
            ProviderToolProblem.NoAndroidVirtualDevice,
            ProviderToolProblem.NoIosRuntime,
            ProviderToolProblem.ProvidersUnreadable("broken"),
            ProviderToolProblem.JavaTooOld(11, 17, "9.0"),
            ProviderToolProblem.GradleTooOld(25, "8.0", "9.1"),
            ProviderToolProblem.AndroidGradlePluginNeedsJava(11, 17, "9.0", JavaSource.ENVIRONMENT),
            ProviderToolProblem.TooOld("1.0", "2.0"),
            ProviderToolProblem.DaemonNotRunning(HostOs.LINUX, null),
        ).forEach { assertEquals(listOf("/x/tool"), tool(it).paths(), it.toString()) }
        val problems = listOf(MultirepoProblem.DeclarationMissing, MultirepoProblem.NotTrusted, MultirepoProblem.ListingFailed("api", null))

        assertEquals(listOf("/x/shop"), InstallationFinding.MultirepoCheck("/x/shop", "shop", listOf("api"), 0, problems).paths())
    }

    private fun tool(problem: ProviderToolProblem): InstallationFinding =
        InstallationFinding.ProviderTool("api", ProviderToolId.GRADLE, "/x/tool".takeIf { problem !is ProviderToolProblem.NotFound }, problem)
}
