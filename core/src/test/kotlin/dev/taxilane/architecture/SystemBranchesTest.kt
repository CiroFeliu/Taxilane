package dev.taxilane.architecture

import kotlin.test.Test
import kotlin.test.assertEquals

class SystemBranchesTest {

    private fun desktop(path: String, vararg lines: String): KotlinSource {
        val fullPath = "desktopApp/src/main/kotlin/dev/taxilane/$path"
        return KotlinSource(fullPath, "desktopApp", "main", (listOf("package dev.taxilane.ui", "") + lines).joinToString("\n") + "\n")
    }

    private fun tree(vararg sources: KotlinSource): SourceTree = SourceTree(sources.toList(), emptyList())

    private fun message(source: KotlinSource, line: Int) =
        "${source.path}:$line: reads isMacOs outside a parameter default or an argument; take the system as a parameter defaulting to isMacOs so tests cover every system's path"

    @Test
    fun `a branch on the real system fails with its file and line, however it is written`() {
        val shortcuts = desktop(
            "ui/Shortcuts.kt",
            "val label = if (isMacOs) \"⌘\" else \"Ctrl\"",
            "val pressed = isMacOs && meta",
            "val windows = !isMacOs",
            "val text = when (isMacOs) { true -> \"a\"; false -> \"b\" }",
            "val kind = \"⌘\".takeIf { isMacOs } ?: \"Ctrl\"",
            "val other = if(isMacOs.not()) 1 else 2",
            "val mac = isMacOs",
        )

        assertEquals((3..9).map { message(shortcuts, it) }, SystemBranches.violations(tree(shortcuts), emptyMap()))
    }

    @Test
    fun `the system as a parameter default, an argument, its declaration, an import or a string passes`() {
        val passing = desktop(
            "ui/Labels.kt",
            "import dev.taxilane.ui.isMacOs",
            "val isMacOs: Boolean = System.getProperty(\"os.name\")?.contains(\"mac\") == true",
            "fun label(mac: Boolean = isMacOs) = if (mac) \"⌘\" else \"Ctrl\"",
            "fun menu(strings: Strings, mac: Boolean = isMacOs): List<String> = buildList {",
            "fun image(dark: Boolean, mac: Boolean = isMacOs): Image =",
            "val vm = ViewModel(isMacOs, other)",
            "val named = label(mac = isMacOs)",
            "    isMacOs,",
            "val hint = \"if (isMacOs) is wrong\"",
        )

        assertEquals(emptyList(), SystemBranches.violations(tree(passing), emptyMap()))
    }

    @Test
    fun `a listed file may keep its count of branches, one more fails and fewer ask to lower the entry`() {
        val tray = desktop("ui/Tray.kt", "val dark = isMacOs && systemDark")
        val grown = desktop("ui/Tray.kt", "val dark = isMacOs && systemDark", "val tip = if (isMacOs) \"a\" else \"b\"")

        assertEquals(emptyList(), SystemBranches.violations(tree(tray), mapOf(tray.path to 1)))
        assertEquals(listOf(message(grown, 3), message(grown, 4)), SystemBranches.violations(tree(grown), mapOf(grown.path to 1)))
        assertEquals(
            listOf("${tray.path}: reads isMacOs on 1 lines, lower its system branch exception from 2", "desktopApp/src/main/kotlin/dev/taxilane/ui/Gone.kt: reads isMacOs on 0 lines, lower its system branch exception from 1"),
            SystemBranches.violations(tree(tray), mapOf(tray.path to 2, "desktopApp/src/main/kotlin/dev/taxilane/ui/Gone.kt" to 1)),
        )
    }
}
