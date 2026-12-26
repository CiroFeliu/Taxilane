package dev.taxilane.architecture

import kotlin.test.Test
import kotlin.test.assertEquals

class ArchitectureRulesTest {

    private val domain = DOMAIN_SOURCES

    private fun main(path: String, text: String): KotlinSource =
        KotlinSource(path, path.substringBefore('/'), "main", text)

    private fun tree(vararg sources: KotlinSource): SourceTree = SourceTree(sources.toList(), emptyList())

    private fun core(path: String, packageName: String, vararg lines: String): KotlinSource =
        main("core/src/main/kotlin/dev/taxilane/$path", (listOf("package $packageName", "") + lines).joinToString("\n"))

    @Test
    fun `a model importing a use case breaks the layers`() {
        val model = core("domain/model/A.kt", "dev.taxilane.domain.model", "import dev.taxilane.domain.usecase.sameDirectory")
        assertEquals(
            listOf("$domain/model/A.kt:3: dev.taxilane.domain.model must not depend on dev.taxilane.domain.usecase (dev.taxilane.domain.usecase.sameDirectory)"),
            CoreLayers.violations(tree(model)),
        )
    }

    @Test
    fun `ports, adapters and use cases keep to their layers`() {
        val port = core("domain/io/P.kt", "dev.taxilane.domain.io", "import dev.taxilane.domain.usecase.WorktreeGroup", "import dev.taxilane.domain.model.Worktree")
        val adapter = core("infrastructure/I.kt", "dev.taxilane.infrastructure", "val a = dev.taxilane.domain.usecase.parse()")
        val useCase = core("domain/usecase/U.kt", "dev.taxilane.domain.usecase", "import dev.taxilane.infrastructure.NioFileManager", "import dev.taxilane.BuildInfo")
        val stray = core("other/O.kt", "dev.taxilane.other")
        assertEquals(listOf(3, 3, 3, 1), CoreLayers.violations(tree(port, adapter, useCase, stray)).map { it.substringAfter(".kt:").substringBefore(':').toInt() })
    }

    @Test
    fun `the engine wires use cases, and nothing in core imports it`() {
        val engine = core("engine/E.kt", "dev.taxilane.engine", "import dev.taxilane.domain.usecase.ListWorktreesUseCase", "import dev.taxilane.infrastructure.NioFileManager")
        val adapter = core("infrastructure/I.kt", "dev.taxilane.infrastructure", "import dev.taxilane.engine.TaxilaneEngine")
        val useCase = core("domain/usecase/U.kt", "dev.taxilane.domain.usecase", "import dev.taxilane.engine.TaxilaneEngine")
        assertEquals(
            listOf(
                "core/src/main/kotlin/dev/taxilane/engine/E.kt:4: dev.taxilane.engine must not depend on dev.taxilane.infrastructure (dev.taxilane.infrastructure.NioFileManager)",
                "core/src/main/kotlin/dev/taxilane/infrastructure/I.kt:3: dev.taxilane.infrastructure must not depend on dev.taxilane.engine (dev.taxilane.engine.TaxilaneEngine)",
                "$domain/usecase/U.kt:3: dev.taxilane.domain.usecase must not depend on dev.taxilane.engine (dev.taxilane.engine.TaxilaneEngine)",
            ),
            CoreLayers.violations(tree(engine, adapter, useCase)),
        )
    }

    @Test
    fun `system access outside the list fails, and a stale entry fails too`() {
        val useCase = core("domain/usecase/U.kt", "dev.taxilane.domain.usecase", "import java.io.File", "val p = System.getProperty(\"os.name\")")
        val listed = core("domain/model/M.kt", "dev.taxilane.domain.model", "import java.nio.file.Path")
        val adapter = core("infrastructure/I.kt", "dev.taxilane.infrastructure", "import java.io.File")
        val exceptions = mapOf(
            "$domain/model/M.kt" to setOf("java.nio.file", "kotlin.io.path"),
            "$domain/model/Gone.kt" to setOf("ProcessBuilder"),
        )
        assertEquals(
            listOf(
                "$domain/usecase/U.kt:3: the domain must not use java.io.File",
                "$domain/usecase/U.kt:4: the domain must not use System.getProperty",
                "$domain/model/M.kt: no longer uses kotlin.io.path, remove it from the system access exceptions",
                "$domain/model/Gone.kt: no longer uses ProcessBuilder, remove it from the system access exceptions",
            ),
            DomainSystemAccess.violations(tree(useCase, listed, adapter), exceptions),
        )
    }

    @Test
    fun `every system api is recognised`() {
        val text = listOf("import java.io.*", "import java.nio.file.Files", "import kotlin.io.path.readText", "val a = System::getProperty", "val b = ProcessBuilder()", "val c = Runtime.getRuntime()", "val d = \"java.io.File\"")
        val found = DomainSystemAccess.found(tree(core("domain/usecase/U.kt", "dev.taxilane.domain.usecase", *text.toTypedArray())))
        assertEquals(DomainSystemAccess.apis.keys.toList(), found.map { it.api })
    }

    @Test
    fun `infrastructure outside the composition roots and CLI internals in the desktop app fail`() {
        val screen = main("desktopApp/src/main/kotlin/dev/taxilane/ui/Screen.kt", "package dev.taxilane.ui\nimport dev.taxilane.infrastructure.NioFileManager\nimport dev.taxilane.cli.CliCommand\n")
        val root = main("desktopApp/src/main/kotlin/dev/taxilane/main.kt", "package dev.taxilane\nimport dev.taxilane.infrastructure.NioFileManager\nimport dev.taxilane.cli.runTaxilane\n")
        val desktopAdapter = main("desktopApp/src/main/kotlin/dev/taxilane/infrastructure/Clipboard.kt", "package dev.taxilane.infrastructure\nval a = dev.taxilane.infrastructure.Other()\n")
        val cliText = main("cli/src/main/kotlin/dev/taxilane/cli/HelpText.kt", "package dev.taxilane.cli\nimport dev.taxilane.infrastructure.NioFileManager\n")
        val cliRoot = main("cli/src/main/kotlin/dev/taxilane/cli/Main.kt", "package dev.taxilane.cli\nimport dev.taxilane.infrastructure.NioFileManager\n")
        assertEquals(
            listOf(
                "desktopApp/src/main/kotlin/dev/taxilane/ui/Screen.kt:2: only main.kt, AppContainer.kt may use infrastructure (dev.taxilane.infrastructure.NioFileManager)",
                "cli/src/main/kotlin/dev/taxilane/cli/HelpText.kt:2: only Main.kt, TaxilaneCli.kt may use infrastructure (dev.taxilane.infrastructure.NioFileManager)",
                "desktopApp/src/main/kotlin/dev/taxilane/ui/Screen.kt:3: the desktop app may only use dev.taxilane.cli.runTaxilane from the CLI (dev.taxilane.cli.CliCommand)",
            ),
            CompositionRoots.violations(tree(screen, root, desktopAdapter, cliText, cliRoot)),
        )
    }

    @Test
    fun `comments fail in any source set and in gradle scripts`() {
        val test = KotlinSource("cli/src/test/kotlin/ATest.kt", "cli", "test", "val retries = 3 // enough for CI\n")
        val script = KotlinSource("build.gradle.kts", "root", "gradle", "/**\n * Docs\n */\nplugins {}\n")
        val clean = main("core/src/main/kotlin/A.kt", "val url = \"https://herdr.dev\"\n")
        assertEquals(
            listOf("cli/src/test/kotlin/ATest.kt:1: comment: // enough for CI", "build.gradle.kts:1: comment: /**"),
            NoComments.violations(SourceTree(listOf(test, clean), listOf(script))),
        )
    }

    @Test
    fun `invisible and bidirectional characters fail in any source set and in gradle scripts`() {
        val override = Char(0x202E)
        val isolate = Char(0x2066)
        val zeroWidth = Char(0x200B)
        val tag = String(Character.toChars(0xE0049))
        val separator = Char(0x2028)
        val test = KotlinSource("core/src/test/kotlin/ATest.kt", "core", "test", "val a = 1\nval name = \"product${override}ipa\"\n")
        val production = main("cli/src/main/kotlin/A.kt", "val b = \"${isolate}x$zeroWidth$tag$separator${Char(0x3164)}\"\n")
        val script = KotlinSource("build.gradle.kts", "root", "gradle", "${Char(0xFEFF)}val c = 1\n")
        val clean = main("core/src/main/kotlin/B.kt", "val name = \"product\\u202Eipa \u00f1 \uD83D\uDE80\"\n")
        val message = "; remove it, or escape it in a string literal"
        assertEquals(
            listOf(
                "core/src/test/kotlin/ATest.kt:2: invisible character U+202E$message",
                "cli/src/main/kotlin/A.kt:1: invisible character U+2066$message",
                "cli/src/main/kotlin/A.kt:1: invisible character U+200B$message",
                "cli/src/main/kotlin/A.kt:1: invisible character U+E0049$message",
                "cli/src/main/kotlin/A.kt:1: invisible character U+2028$message",
                "cli/src/main/kotlin/A.kt:1: invisible character U+3164$message",
                "build.gradle.kts:1: invisible character U+FEFF$message",
            ),
            InvisibleCharacters.violations(SourceTree(listOf(test, production, clean), listOf(script))),
        )
    }

    @Test
    fun `shells outside the list and Runtime exec fail, and a stale entry fails too`() {
        val useCase = core("domain/usecase/U.kt", "dev.taxilane.domain.usecase", "val c = listOf(\"bash\", \"-c\", script)", "val p = Runtime.getRuntime().exec(line)")
        val listed = core("infrastructure/Editor.kt", "dev.taxilane.infrastructure", "val c = listOf(\"sh\", \"-c\", detached)")
        val hooks = core("domain/usecase/Hooks.kt", "dev.taxilane.domain.usecase", "val matcher = \"Bash\"")
        val test = KotlinSource("core/src/test/kotlin/ATest.kt", "core", "test", "val c = listOf(\"zsh\")\n")
        val gone = "core/src/main/kotlin/dev/taxilane/infrastructure/Gone.kt"
        assertEquals(
            listOf(
                "$domain/usecase/U.kt:4: commands run as argv through the executor, never Runtime.exec",
                "$domain/usecase/U.kt:3: runs the shell \"bash\"; pass commands as argv",
                "$gone: no longer names a shell, remove it from the argv exceptions",
            ),
            ArgvCommands.violations(tree(useCase, listed, hooks, test), setOf(listed.path, gone)),
        )
    }

    @Test
    fun `long files fail unless capped, and caps fail once stale`() {
        fun lines(count: Int) = "val a = 1\n".repeat(count)
        val large = main("core/src/main/kotlin/Large.kt", lines(450))
        val grown = main("core/src/main/kotlin/Grown.kt", lines(510))
        val capped = main("core/src/main/kotlin/Capped.kt", lines(600))
        val shrunk = main("core/src/main/kotlin/Shrunk.kt", lines(400))
        val test = KotlinSource("core/src/test/kotlin/LongTest.kt", "core", "test", lines(900))
        val caps = mapOf(grown.path to 500, capped.path to 600, shrunk.path to 420, "core/src/main/kotlin/Gone.kt" to 800)
        assertEquals(
            listOf(
                "core/src/main/kotlin/Large.kt: has 450 lines, over its cap of 400",
                "core/src/main/kotlin/Grown.kt: has 510 lines, over its cap of 500",
                "core/src/main/kotlin/Shrunk.kt: has 400 lines, remove it from the file length caps",
                "core/src/main/kotlin/Gone.kt: no longer exists, remove it from the file length caps",
            ),
            FileLength.violations(tree(large, grown, capped, shrunk, test), caps),
        )
    }

    @Test
    fun `a cap more than the margin over its file fails asking to lower it`() {
        fun lines(count: Int) = "val a = 1\n".repeat(count)
        val loose = main("core/src/main/kotlin/Loose.kt", lines(489))
        val close = main("core/src/main/kotlin/Close.kt", lines(490))
        val caps = mapOf(loose.path to 500, close.path to 500)
        assertEquals(
            listOf("core/src/main/kotlin/Loose.kt: has 489 lines, more than 10 under its cap of 500; lower the cap to 489"),
            FileLength.violations(tree(loose, close), caps),
        )
    }

    @Test
    fun `only one file decides what an invisible character is`() {
        val category = main("core/src/main/kotlin/A.kt", "val a = 1\nval b = Character.getType(c) == Character.FORMAT.toInt()\n")
        val pattern = main("cli/src/main/kotlin/B.kt", "val a = Regex(\"[\\\\p{Cc}\\\\p{Cf}]\")\n")
        val home = main(InvisibleCharacterDefinition.HOME, "val a = Character.FORMAT\n")
        val other = main("core/src/main/kotlin/C.kt", "val a = OutputFormat.FORMAT\n")
        val message = "decides what an invisible character is; use hasInvisibleCharacters or printable"
        assertEquals(
            listOf("core/src/main/kotlin/A.kt:2: $message", "cli/src/main/kotlin/B.kt:1: $message"),
            InvisibleCharacterDefinition.violations(tree(category, pattern, home, other)),
        )
    }

    @Test
    fun `texts of the CLI and the app don't show a multirepo's name or path as it is`() {
        val command = main("cli/src/main/kotlin/A.kt", "val a = \"in \${multirepo.name}\"\nout.line(multirepo.declarationPath)\nout.line(printable(multirepo.folder))\n")
        val view = main("desktopApp/src/main/kotlin/B.kt", "Text(state.multirepo?.folder, style)\nText(multirepo.shownName)\nopen(multirepo.folder)\n")
        val message = "shows a multirepo's name or path as it is; use shownName or printable"
        assertEquals(
            listOf("cli/src/main/kotlin/A.kt:1: $message", "cli/src/main/kotlin/A.kt:2: $message", "desktopApp/src/main/kotlin/B.kt:1: $message"),
            ShownMultirepos.violations(tree(command, view)),
        )
    }

    @Test
    fun `texts of the CLI and the app don't show a declared command as it is`() {
        val command = main(
            "cli/src/main/kotlin/A.kt",
            "append(\"run \${pool.acquireSource}\")\nout.line(subject.commands.joinToString())\nval a = command.joinToString(\" \")\n" +
                "append(\"run \${ShellQuoting.shownCommand(pool.acquireSource)}\")\nval b = names.joinToString()\n",
        )
        val view = main("desktopApp/src/main/kotlin/B.kt", "Text(\"\${pool.releaseSource}\")\nsubject.commands.forEach { Text(ShellQuoting.shownCommand(it)) }\n")
        val message = "shows a declared command as it is; use ShellQuoting.shownCommand"
        assertEquals(
            listOf(1, 2, 3).map { "cli/src/main/kotlin/A.kt:$it: $message" } + "desktopApp/src/main/kotlin/B.kt:1: $message",
            ShownCommands.violations(tree(command, view)),
        )
    }

    @Test
    fun `files directly in an exempt folder have no length limit, and exemptions fail once stale`() {
        fun lines(count: Int) = "val a = 1\n".repeat(count)
        val i18n = "desktopApp/src/main/kotlin/dev/taxilane/ui/i18n"
        val table = main("$i18n/EnglishStrings.kt", lines(1200))
        val nested = main("$i18n/nested/Logic.kt", lines(450))
        val short = main("desktopApp/src/main/kotlin/dev/taxilane/ui/shell/Short.kt", lines(10))
        val caps = mapOf("$i18n/EnglishStrings.kt" to 1200, "$i18n/Gone.kt" to 500)
        val exempt = mapOf(i18n to "translation tables", "desktopApp/src/main/kotlin/dev/taxilane/ui/shell" to "reason", "desktopApp/src/main/kotlin/dev/taxilane/ui/gone" to "reason")
        assertEquals(
            listOf(
                "$i18n/nested/Logic.kt: has 450 lines, over its cap of 400",
                "$i18n/EnglishStrings.kt: is in an exempt folder, remove it from the file length caps",
                "$i18n/Gone.kt: is in an exempt folder, remove it from the file length caps",
                "desktopApp/src/main/kotlin/dev/taxilane/ui/shell: has no file over 400 lines, remove it from the file length exemptions",
                "desktopApp/src/main/kotlin/dev/taxilane/ui/gone: has no file over 400 lines, remove it from the file length exemptions",
            ),
            FileLength.violations(tree(table, nested, short), caps, exempt),
        )
    }
}
