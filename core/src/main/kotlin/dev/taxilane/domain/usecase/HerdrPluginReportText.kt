package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.HerdrPluginState
import dev.taxilane.domain.model.HerdrPluginStatus

internal object HerdrPluginReportText {

    fun summary(status: HerdrPluginStatus): String = when (status.state) {
        HerdrPluginState.INSTALLED -> "Taxilane's Herdr plugin is installed"
        HerdrPluginState.DISABLED -> "Taxilane's Herdr plugin is disabled in Herdr"
        HerdrPluginState.BROKEN -> brokenSummary(status.plugin?.root, status.plugin?.warnings.orEmpty())
        HerdrPluginState.MISSING -> "Taxilane's Herdr plugin isn't installed"
        HerdrPluginState.UNKNOWN -> listOfNotNull("Couldn't check Taxilane's Herdr plugin", status.error).joinToString(": ")
    }

    fun fix(status: HerdrPluginStatus): String = when (status.state) {
        HerdrPluginState.UNKNOWN -> "Make 'herdr plugin list' work, then check again"
        HerdrPluginState.BROKEN -> "Run 'taxilane hooks install --herdr', or reinstall it from ${InstallationReportText.PREFERENCES}"
        else -> "Run 'taxilane hooks install --herdr', or install it from ${InstallationReportText.PREFERENCES}"
    }

    private fun brokenSummary(root: String?, warnings: List<String>): String {
        val plugin = listOfNotNull("Taxilane's Herdr plugin", root).joinToString(" in ")
        return (listOf("$plugin is broken") + listOf(warnings.joinToString("; ")).filter { it.isNotEmpty() }).joinToString(": ")
    }
}
