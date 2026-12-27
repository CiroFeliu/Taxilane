package dev.taxilane.architecture

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesignRulesTest {

    private fun source(path: String, sourceSet: String, vararg lines: String): KotlinSource =
        KotlinSource(path, path.substringBefore('/'), sourceSet, lines.joinToString("\n") + "\n")

    private fun core(path: String, packageName: String, vararg lines: String): KotlinSource =
        source("core/src/main/kotlin/dev/taxilane/$path", "main", "package $packageName", "", *lines)

    private fun useCase(file: String, vararg lines: String): KotlinSource =
        core("domain/usecase/$file", "dev.taxilane.domain.usecase", *lines)

    private fun tree(vararg sources: KotlinSource): SourceTree = SourceTree(sources.toList(), emptyList())

    private val vocabulary = setOf("herdr", "orca", "zellij", "flutter", "avd")

    @Test
    fun `a worktree model field naming a runner fails, also through its type`() {
        val removal = useCase(
            "RemoveWorktreeUseCase.kt",
            "data class WorktreeRemoval(",
            "    val zellijFailure: WorktreeError? = null,",
            "    val branch: BranchDeletion? = null,",
            "    val avds: AvdDeletion = AvdDeletion(),",
            ")",
        )
        val worktree = core("domain/model/Worktree.kt", "dev.taxilane.domain.model", "data class Worktree(val path: String, val prepared: FlutterPubGet? = null)")
        assertEquals(
            listOf(
                "${removal.path}:4: WorktreeRemoval.zellijFailure names the runner or platform \"zellij\"; attach it to the worktree from outside the model",
                "${removal.path}:6: WorktreeRemoval.avds names the runner or platform \"avd\"; attach it to the worktree from outside the model",
                "${worktree.path}:3: Worktree.prepared names the runner or platform \"flutter\"; attach it to the worktree from outside the model",
            ),
            ModelVocabulary.violations(tree(removal, worktree), emptySet(), vocabulary),
        )
    }

    @Test
    fun `nested classes and other models are not checked, and a stale vocabulary entry fails`() {
        val owner = core("domain/model/ComposeProject.kt", "dev.taxilane.domain.model", "sealed interface Owner {", "    data class Worktree(val herdr: String) : Owner", "}")
        val other = core("domain/model/Orca.kt", "dev.taxilane.domain.model", "data class OrcaWorkspace(val orca: String)")
        assertEquals(
            listOf("Worktree.flutter: no longer names a runner or platform, remove it from the model vocabulary exceptions"),
            ModelVocabulary.violations(tree(owner, other), setOf("Worktree.flutter"), vocabulary),
        )
    }

    @Test
    fun `the vocabulary holds every declared runner and provider and leaves generic words out`() {
        assertTrue(ModelVocabulary.vocabulary.containsAll(setOf("herdr", "orca", "emulator", "simulator", "docker", "compose", "pods", "avd")))
        assertTrue("app" !in ModelVocabulary.vocabulary)
    }

    @Test
    fun `a runner built outside the engine fails`() {
        val runner = useCase("HerdrAgentRunner.kt", "class HerdrAgentRunner(", "    private val client: HerdrClient,", ") : AgentRunner {", "}")
        val cli = source("cli/src/main/kotlin/dev/taxilane/cli/Cli.kt", "main", "package dev.taxilane.cli", "val r = HerdrAgentRunner(client)")
        val engine = core("engine/TaxilaneEngine.kt", "dev.taxilane.engine", "val r = HerdrAgentRunner(client)")
        val unrelated = core("domain/model/AgentNotification.kt", "dev.taxilane.domain.model", "enum class AgentRunner { HERDR, ORCA }", "val f = HerdrAgentRunnerFactory(x)")
        val qualified = source("desktopApp/src/main/kotlin/dev/taxilane/ui/Vm.kt", "main", "package dev.taxilane.ui", "val r = dev.taxilane.domain.usecase.HerdrAgentRunner(client)", "val m = listOf(::HerdrAgentRunner)")
        assertEquals(
            listOf(
                "cli/src/main/kotlin/dev/taxilane/cli/Cli.kt:2: constructs HerdrAgentRunner; runners are constructed only in the engine",
                "desktopApp/src/main/kotlin/dev/taxilane/ui/Vm.kt:2: constructs HerdrAgentRunner; runners are constructed only in the engine",
                "desktopApp/src/main/kotlin/dev/taxilane/ui/Vm.kt:3: constructs HerdrAgentRunner; runners are constructed only in the engine",
            ),
            RunnerConstruction.violations(tree(runner, cli, engine, unrelated, qualified)),
        )
    }

    @Test
    fun `without runners nothing is reported`() {
        assertEquals(emptyList(), RunnerConstruction.violations(tree()))
    }

    @Test
    fun `a launcher or a runner's open use case built outside core fails`() {
        val inCore = useCase("OrcaAgentRunner.kt", "val o = OpenWorktreeInOrcaUseCase(config, OrcaAgentLauncher(orca))")
        val cli = source("cli/src/main/kotlin/dev/taxilane/cli/Cli.kt", "main", "package dev.taxilane.cli", "val l = HerdrAppAgentLauncher(app)")
        val app = source(
            "desktopApp/src/main/kotlin/dev/taxilane/Wiring.kt",
            "main",
            "package dev.taxilane",
            "val o = OpenWorktreeInOrcaUseCase(config)",
            "val g = ::OpenGroupInHerdrUseCase",
            "val m = OpenMultirepoAgentInHerdrAppUseCase(launcher)",
            "val t = OpenWorktreeInTerminalUseCase(config, terminals)",
            "val f = FocusOrcaTerminalUseCase(orca)",
        )
        val advice = "open through a runner of the engine's AgentRunnerFactory"
        assertEquals(
            listOf(
                "cli/src/main/kotlin/dev/taxilane/cli/Cli.kt:2: constructs HerdrAppAgentLauncher; $advice",
                "desktopApp/src/main/kotlin/dev/taxilane/Wiring.kt:2: constructs OpenWorktreeInOrcaUseCase; $advice",
                "desktopApp/src/main/kotlin/dev/taxilane/Wiring.kt:3: constructs OpenGroupInHerdrUseCase; $advice",
                "desktopApp/src/main/kotlin/dev/taxilane/Wiring.kt:4: constructs OpenMultirepoAgentInHerdrAppUseCase; $advice",
            ),
            RunnerConstruction.violations(tree(inCore, cli, app)),
        )
    }

    @Test
    fun `an agent detector built outside the engine fails`() {
        val declaration = useCase("DetectRunningAgentsUseCase.kt", "class DetectRunningAgentsUseCase(", "    private val executor: ShellCommandExecutor,", ")")
        val engine = core("engine/TaxilaneEngine.kt", "dev.taxilane.engine", "val d = DetectRunningAgentsUseCase(executor)")
        val nested = core("engine/parts/Part.kt", "dev.taxilane.engine.parts", "val d = DetectRunningAgentsUseCase(executor)")
        val cli = source("cli/src/main/kotlin/dev/taxilane/cli/Cli.kt", "main", "package dev.taxilane.cli", "val d = DetectRunningAgentsUseCase(executor)", "val r = ::DetectRunningAgentsUseCase")
        val message = "constructs DetectRunningAgentsUseCase; use the engine's detectRunningAgents, which knows every runner"
        assertEquals(
            listOf("cli/src/main/kotlin/dev/taxilane/cli/Cli.kt:2: $message", "cli/src/main/kotlin/dev/taxilane/cli/Cli.kt:3: $message"),
            AgentDetectorConstruction.violations(tree(declaration, engine, nested, cli)),
        )
    }

    @Test
    fun `defaults are found through parentheses, lambdas and generic types`() {
        val subject = useCase(
            "CreateUseCase.kt",
            "class CreateUseCase internal constructor(",
            "    private val config: ProjectConfig,",
            "    private val pairs: Map<String, List<Int>> = emptyMap(),",
            "    private val now: () -> Long = { clock(1, 2) },",
            "    @Volatile private var retries: Int = maxOf(1, 2),",
            "    val check: (Int) -> Boolean,",
            ") {",
            "}",
        )
        val parameters = UseCaseDefaults.defaults(tree(subject)).values.single()
        assertEquals(listOf("pairs" to 5, "now" to 6, "retries" to 7), parameters.map { it.name to it.line })
    }

    @Test
    fun `comparisons in defaults don't hide the parameters after them`() {
        val subject = useCase("FooUseCase.kt", "class FooUseCase(val keep: (Int) -> Boolean = { it > 0 }, val clock: Clock = Clock.System, val n: Int = if (a < b) 1 else 2, val last: Int = 1)")
        assertEquals(listOf("keep", "clock", "n", "last"), UseCaseDefaults.defaults(tree(subject)).values.single().map { it.name })
    }

    @Test
    fun `annotated and generic classes are read with their parameters and supertypes`() {
        val model = core("domain/model/Worktree.kt", "dev.taxilane.domain.model", "@Serializable data class Worktree(val orcaFailure: String?)")
        val generic = core("domain/usecase/Generic.kt", "dev.taxilane.domain.usecase", "class Generic<T> : AgentRunner {", "}")
        assertEquals(listOf("orcaFailure"), Declarations.classes(model).single().parameters.map { it.name })
        assertEquals(listOf("AgentRunner"), Declarations.classes(generic).single().supertypes)
    }

    @Test
    fun `a new default fails, a grown count fails and a lowered count asks to lower the entry`() {
        val fresh = useCase("NewUseCase.kt", "class NewUseCase(private val fileManager: FileManager? = null)")
        val grown = useCase("GrownUseCase.kt", "class GrownUseCase(val a: Int = 1, val b: Int = 2)")
        val lowered = useCase("LoweredUseCase.kt", "class LoweredUseCase(val a: Int = 1, val b: Int)")
        val clean = useCase("CleanUseCase.kt", "class CleanUseCase(val a: Int)")
        val exceptions = mapOf("GrownUseCase" to 1, "LoweredUseCase" to 2, "CleanUseCase" to 1, "GoneUseCase" to 3, "SameUseCase" to 1)
        val same = useCase("SameUseCase.kt", "class SameUseCase(val a: Int = 1)")
        assertEquals(
            listOf(
                "${fresh.path}:3: NewUseCase's parameter fileManager has a default value; pass it from the engine",
                "GrownUseCase: has 2 parameters with a default value, over its listed 1",
                "LoweredUseCase: has 1 parameters with a default value, lower its entry from 2 to 1",
                "CleanUseCase: has no parameter with a default value, remove it from the use case default exceptions",
                "GoneUseCase: no longer exists, remove it from the use case default exceptions",
            ),
            UseCaseDefaults.violations(tree(fresh, grown, lowered, clean, same), exceptions),
        )
    }

    private fun engineClasses(ports: String = "EnginePorts") = arrayOf(
        core("domain/io/EnginePorts.kt", "dev.taxilane.domain.io", "data class $ports(val executor: ShellCommandExecutor)"),
        core("engine/EngineOptions.kt", "dev.taxilane.engine", "data class EngineOptions(val clock: () -> Instant = Instant::now)"),
        core("engine/TaxilaneEngine.kt", "dev.taxilane.engine", "class TaxilaneEngine(val ports: EnginePorts)"),
        useCase("OrcaDeviceLookups.kt", "class OrcaDeviceLookups(val heldPhysicalDevice: suspend (String) -> String?)"),
    )

    @Test
    fun `defaults of launchers, runners and the engine's classes fail unless listed with their count`() {
        val launcher = useCase("ZellijAgentLauncher.kt", "class ZellijAgentLauncher(", "    val takesFocus: Boolean = true,", ")")
        val runner = useCase("ZellijAgentRunner.kt", "class ZellijAgentRunner(val a: Int = 1, val b: Int = 2) : AgentRunner")
        val lowered = useCase("OtherAgentRunner.kt", "class OtherAgentRunner(val a: Int = 1, val b: Int) : AgentRunner")
        val unrelated = useCase("Naming.kt", "class Naming(val registry: Registry? = null)")
        val exceptions = mapOf("EngineOptions" to 1, "ZellijAgentRunner" to 1, "OtherAgentRunner" to 2, "GoneAgentRunner" to 1)
        assertEquals(
            listOf(
                "${launcher.path}:4: ZellijAgentLauncher's parameter takesFocus has a default value; pass it where the engine is assembled",
                "ZellijAgentRunner: has 2 parameters with a default value, over its listed 1",
                "OtherAgentRunner: has 1 parameters with a default value, lower its entry from 2 to 1",
                "GoneAgentRunner: no longer exists, remove it from the engine default exceptions",
            ),
            EngineDefaults.violations(tree(*engineClasses(), launcher, runner, lowered, unrelated), exceptions),
        )
    }

    @Test
    fun `a renamed engine class fails instead of leaving the rule`() {
        assertEquals(
            listOf("EnginePorts: not found in core; the engine default rule checks it by name, update the rule"),
            EngineDefaults.violations(tree(*engineClasses(ports = "Ports")), mapOf("EngineOptions" to 1)),
        )
    }

    @Test
    fun `typed errors are the sealed exception hierarchies and their subclasses`() {
        val errors = core(
            "domain/model/WorktreeError.kt",
            "dev.taxilane.domain.model",
            "sealed class WorktreeError(override val message: String) : Exception(message) {",
            "    class BranchInUse(branch: String) : WorktreeError(branch)",
            "}",
            "class CustomPoolFailure(val problem: String) : WorktreeError(problem)",
            "sealed class Shape : Comparable<Shape>",
            "class Plain : Exception()",
        )
        assertEquals(setOf("WorktreeError", "BranchInUse", "CustomPoolFailure"), TypedThrows.typedErrors(tree(errors)))
    }

    @Test
    fun `untyped throws and precondition helpers fail, rethrows and own functions do not`() {
        val errors = core("domain/model/WorktreeError.kt", "dev.taxilane.domain.model", "sealed class WorktreeError(message: String) : Exception(message) {", "    class BranchInUse(b: String) : WorktreeError(b)", "}")
        val subject = useCase(
            "SubjectUseCase.kt",
            "fun a() { throw IOException(\"could not read\") }",
            "fun b(name: String) { require(name.isNotBlank()) }",
            "fun c(b: String) { throw WorktreeError.BranchInUse(b) }",
            "fun d(e: Throwable) { throw e }",
            "fun e() { runCatching { check() } }",
            "fun f() { other.error(\"x\") }",
        )
        val own = useCase("OwnUseCase.kt", "private fun check(folder: String) = folder", "fun g() = check(\"x\")")
        val listed = useCase("ListedUseCase.kt", "fun h() { error(\"boom\") }")
        assertEquals(
            listOf(
                "${subject.path}:3: throws IOException, which is not a typed domain error",
                "${subject.path}:4: calls require, which throws an untyped exception",
                "$DOMAIN_SOURCES/usecase/Gone.kt: throws only typed errors now, remove it from the typed throw exceptions",
            ),
            TypedThrows.violations(tree(errors, subject, own, listed), setOf(listed.path, "$DOMAIN_SOURCES/usecase/Gone.kt")),
        )
    }

    @Test
    fun `spanish text is found by letters and by words, and English text is not`() {
        assertTrue(EnglishText.isSpanish("copia fallida de \$source"))
        assertTrue(EnglishText.isSpanish("Arranque más rápido"))
        assertTrue(EnglishText.isSpanish("el fichero de la rama"))
        assertTrue(!EnglishText.isSpanish("ls -la de/main con-figured delegate"))
        assertTrue(!EnglishText.isSpanish("Speak to the user in English"))
    }

    @Test
    fun `spanish text fails in production and fixtures, not in tests, exempt folders or listed literals`() {
        val fixture = source("core/src/testFixtures/kotlin/dev/taxilane/domain/FakeFileManager.kt", "testFixtures", "val m = \"copia fallida de \$source\"")
        val test = source("core/src/test/kotlin/ATest.kt", "test", "val s = \"Novedades de la app\"")
        val table = source("desktopApp/src/main/kotlin/dev/taxilane/ui/i18n/SpanishStrings.kt", "main", "val s = \"Novedades de la app\"")
        val listed = useCase("TourScript.kt", "val s = \"in Spanish (español)\"")
        val exceptions = mapOf(listed.path to mapOf("in Spanish (español)" to "reason", "gone" to "reason"))
        assertEquals(
            listOf(
                "${fixture.path}:1: Spanish text in \"copia fallida de \$source\"; code text is written in English",
                "${listed.path}: no longer has \"gone\", remove it from the English text exceptions",
            ),
            EnglishText.violations(tree(fixture, test, table, listed), setOf("desktopApp/src/main/kotlin/dev/taxilane/ui/i18n"), exceptions),
        )
    }

    @Test
    fun `the legacy fake cap fails above and below the count`() {
        val fake = source("core/src/testFixtures/kotlin/dev/taxilane/domain/FakeFileManager.kt", "testFixtures", "class FakeFileManager")
        val user = source("core/src/test/kotlin/ATest.kt", "test", "val f = FakeFileManager()")
        val mention = source("core/src/test/kotlin/BTest.kt", "test", "val s = \"FakeFileManager\"")
        val production = core("domain/A.kt", "dev.taxilane.domain", "val f = FakeFileManager()")
        val sources = tree(fake, user, mention, production)
        assertEquals(emptyList(), LegacyFileManagerFake.violations(sources, 1))
        assertEquals(listOf("1 test files use FakeFileManager, over its cap of 0; new tests use InMemoryFileManager"), LegacyFileManagerFake.violations(sources, 0))
        assertEquals(listOf("1 test files use FakeFileManager, lower its cap from 2 to 1"), LegacyFileManagerFake.violations(sources, 2))
    }

    @Test
    fun `a hand-written atomic move fails with its file and line, and the helper, strings and tests pass`() {
        val store = core(
            "infrastructure/NioStore.kt",
            "dev.taxilane.infrastructure",
            "val temporary = Files.createTempFile(folder, \".store\", \".tmp\")",
            "Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE)",
        )
        val helper = source(AtomicMoves.HELPER, "main", "package dev.taxilane.infrastructure", "Files.move(from, to, StandardCopyOption.ATOMIC_MOVE)")
        val literal = core("infrastructure/Messages.kt", "dev.taxilane.infrastructure", "val hint = \"use ATOMIC_MOVE\"")
        val test = source("core/src/test/kotlin/dev/taxilane/infrastructure/StoreTest.kt", "test", "package dev.taxilane.infrastructure", "Files.move(a, b, StandardCopyOption.ATOMIC_MOVE)")
        assertEquals(
            listOf("${store.path}:4: moves a file atomically by hand; use writeAtomically or moveAtomically from AtomicWrite.kt"),
            AtomicMoves.violations(tree(store, helper, literal, test)),
        )
    }

    @Test
    fun `reading the system clock fails in the command line only`() {
        val lines = arrayOf("package dev.taxilane.cli", "val a = System.currentTimeMillis()", "val b: () -> Long = System::currentTimeMillis", "val c = Instant.now()", "val d = TimeSource.Monotonic")
        val cli = source("cli/src/main/kotlin/dev/taxilane/cli/Feed.kt", "main", *lines)
        val test = source("cli/src/test/kotlin/dev/taxilane/cli/FeedTest.kt", "test", *lines)
        val core = core("infrastructure/Records.kt", "dev.taxilane.infrastructure", *lines)
        assertEquals(
            listOf(2, 3).map { "${cli.path}:$it: reads the system clock in milliseconds, which can be set back; measure elapsed time with a TimeSource" },
            CliClock.violations(tree(cli, test, core)),
        )
    }
}
