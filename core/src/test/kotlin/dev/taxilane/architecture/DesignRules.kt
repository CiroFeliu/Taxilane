package dev.taxilane.architecture

import dev.taxilane.domain.model.RunnerId
import dev.taxilane.domain.model.Stack
import dev.taxilane.domain.model.SuggestedProvider

private const val USECASE_SOURCES = "$DOMAIN_SOURCES/usecase/"
private const val ENGINE_PACKAGE = "$PROJECT_PACKAGE.engine"

private fun stale(path: String, message: String): String = "$path: $message"

private fun words(name: String): List<String> =
    name.split(Regex("(?<=[a-z0-9])(?=[A-Z])|[^A-Za-z0-9]+")).filter { it.isNotEmpty() }.map { it.lowercase() }

object ModelVocabulary {

    val models = setOf("Worktree", "WorktreeRemoval", "ProvisionedFiles", "CleanupReport")
    private val platformsWithoutEnum = setOf("pods", "cocoapods", "avd")
    private val genericWords = setOf("app")

    val vocabulary: Set<String> by lazy {
        val declared = RunnerId.entries.map { it.name } + SuggestedProvider.entries.map { it.name } + Stack.entries.map { it.name }
        declared.flatMap { words(it) }.toSet() - genericWords + platformsWithoutEnum
    }

    private fun platformIn(text: String, vocabulary: Set<String>): String? =
        words(text).firstNotNullOfOrNull { word -> word.takeIf { it in vocabulary } ?: word.removeSuffix("s").takeIf { it in vocabulary } }

    fun violations(tree: SourceTree, exceptions: Set<String>, vocabulary: Set<String> = this.vocabulary): List<String> {
        val found = tree.production("core").filter { it.path.startsWith("$DOMAIN_SOURCES/") }
            .flatMap { Declarations.classes(it) }
            .filter { it.isTopLevel && it.name in models }
            .flatMap { model ->
                model.parameters.mapNotNull { parameter ->
                    (platformIn(parameter.name, vocabulary) ?: platformIn(parameter.type, vocabulary))
                        ?.let { Triple(model, parameter, it) }
                }
            }
        val unlisted = found.filterNot { (model, parameter, _) -> "${model.name}.${parameter.name}" in exceptions }
            .map { (model, parameter, platform) ->
                "${model.source.location(parameter.line)}: ${model.name}.${parameter.name} names the runner or platform \"$platform\"; attach it to the worktree from outside the model"
            }
        val foundKeys = found.map { (model, parameter, _) -> "${model.name}.${parameter.name}" }.toSet()
        val staleEntries = exceptions.filterNot { it in foundKeys }
            .map { stale(it, "no longer names a runner or platform, remove it from the model vocabulary exceptions") }
        return unlisted + staleEntries
    }
}

object RunnerConstruction {

    private const val RUNNER_PIECES = """\w+AgentLauncher|Open\w+In(?:HerdrApp|Herdr|Orca)UseCase"""

    fun runners(tree: SourceTree): Set<String> = tree.kotlinSources.filter { it.isProduction }
        .flatMap { Declarations.classes(it) }
        .filter { declaration -> declaration.supertypes.any { it.substringAfterLast('.') == "AgentRunner" } }
        .map { it.name }
        .toSet()

    fun violations(tree: SourceTree): List<String> {
        val runners = runners(tree)
        val outsideEngine = tree.kotlinSources.filter { it.isProduction && !it.packageName.isInPackage(ENGINE_PACKAGE) }
        val built = if (runners.isEmpty()) emptyList() else constructions(outsideEngine, runners.joinToString("|"), "runners are constructed only in the engine")
        val outsideCore = tree.kotlinSources.filter { it.isProduction && it.module != "core" }
        return built + constructions(outsideCore, RUNNER_PIECES, "open through a runner of the engine's AgentRunnerFactory")
    }

    private fun constructions(sources: List<KotlinSource>, names: String, advice: String): List<String> {
        val construction = Regex("""(?<!\w)(?<!class )($names)\s*\(|::($names)\b""")
        return sources.flatMap { source ->
            source.scanned.code.withIndex().flatMap { (index, code) ->
                construction.findAll(code).map { match ->
                    val name = match.groupValues[1].ifEmpty { match.groupValues[2] }
                    "${source.location(index + 1)}: constructs $name; $advice"
                }
            }
        }
    }

    private fun String.isInPackage(packageName: String): Boolean = this == packageName || startsWith("$packageName.")
}

class ConstructorDefaults(private val listName: String, private val advice: String) {

    fun defaults(classes: List<ClassDeclaration>): Map<ClassDeclaration, List<Parameter>> =
        classes.associateWith { declaration -> declaration.parameters.filter { it.hasDefault } }

    fun violations(classes: List<ClassDeclaration>, exceptions: Map<String, Int>): List<String> {
        val defaults = defaults(classes)
        val counts = defaults.entries.associate { (declaration, parameters) -> declaration.name to parameters.size }
        val unlisted = defaults.filterKeys { it.name !in exceptions }.flatMap { (declaration, parameters) ->
            parameters.map { "${declaration.source.location(it.line)}: ${declaration.name}'s parameter ${it.name} has a default value; $advice" }
        }
        val listed = exceptions.mapNotNull { (name, listed) ->
            val count = counts[name]
            when {
                count == null -> stale(name, "no longer exists, remove it from the $listName")
                count > listed -> stale(name, "has $count parameters with a default value, over its listed $listed")
                count == 0 -> stale(name, "has no parameter with a default value, remove it from the $listName")
                count < listed -> stale(name, "has $count parameters with a default value, lower its entry from $listed to $count")
                else -> null
            }
        }
        return unlisted + listed
    }
}

object UseCaseDefaults {

    private val rule = ConstructorDefaults("use case default exceptions", "pass it from the engine")

    private fun useCases(tree: SourceTree): List<ClassDeclaration> =
        tree.production("core").filter { it.path.startsWith(USECASE_SOURCES) }
            .flatMap { Declarations.classes(it) }
            .filter { it.name.endsWith("UseCase") }

    fun defaults(tree: SourceTree): Map<ClassDeclaration, List<Parameter>> = rule.defaults(useCases(tree))

    fun violations(tree: SourceTree, exceptions: Map<String, Int>): List<String> = rule.violations(useCases(tree), exceptions)
}

object EngineDefaults {

    private val rule = ConstructorDefaults("engine default exceptions", "pass it where the engine is assembled")
    private val required = setOf("EnginePorts", "EngineOptions", "TaxilaneEngine", "OrcaDeviceLookups")
    private val suffixes = listOf("AgentLauncher", "AgentRunner")

    fun violations(tree: SourceTree, exceptions: Map<String, Int>): List<String> {
        val classes = tree.production("core").flatMap { Declarations.classes(it) }
        val checked = classes.filter { declaration ->
            declaration.name in required ||
                declaration.source.path.startsWith(USECASE_SOURCES) && suffixes.any { declaration.name.endsWith(it) }
        }
        val missing = (required - checked.map { it.name }.toSet())
            .map { stale(it, "not found in core; the engine default rule checks it by name, update the rule") }
        return missing + rule.violations(checked, exceptions)
    }
}

object TypedThrows {

    private val exceptionBases = setOf("Exception", "Throwable", "RuntimeException")
    private val constructedThrow = Regex("""\bthrow\s+([A-Z]\w*)(?:\.\w+)*\s*\(""")
    private val preconditions = listOf("error", "check", "require", "checkNotNull", "requireNotNull")

    fun typedErrors(tree: SourceTree): Set<String> {
        val declarations = tree.production("core").flatMap { Declarations.classes(it) }
        val parents = declarations.associate { it.name to it.supertypes.map { type -> type.substringAfterLast('.') } }
        val sealed = declarations.filter { it.isSealed }.map { it.name }.toSet()
        fun isException(name: String, seen: Set<String>): Boolean =
            name in exceptionBases || (name !in seen && parents[name].orEmpty().any { isException(it, seen + name) })
        fun isTyped(name: String, seen: Set<String>): Boolean =
            name !in seen && ((name in sealed && isException(name, emptySet())) || parents[name].orEmpty().any { isTyped(it, seen + name) })
        return parents.keys.filter { isTyped(it, emptySet()) }.toSet()
    }

    fun violations(tree: SourceTree, exceptions: Set<String>): List<String> {
        val typed = typedErrors(tree)
        val found = tree.production("core").filter { it.path.startsWith(USECASE_SOURCES) }.flatMap { source ->
            val ownFunctions = preconditions.filter { name -> source.scanned.code.any { Regex("""\bfun\s+$name\s*\(""").containsMatchIn(it) } }
            val calls = Regex("""(?<![\w.])(${(preconditions - ownFunctions.toSet()).joinToString("|")})\s*\(""")
            val raw = source.text.split('\n')
            source.scanned.code.withIndex().flatMap { (index, code) ->
                val thrown = constructedThrow.findAll(code).map { it.groupValues[1] }.filterNot { it in typed }
                    .map { "throws $it, which is not a typed domain error" }
                val called = calls.findAll(code)
                    .filterNot { code.substring(0, it.range.first).trimEnd().endsWith("fun") }
                    .filterNot { raw[index].substring(it.range.last + 1).trimStart().startsWith(")") }
                    .map { "calls ${it.groupValues[1]}, which throws an untyped exception" }
                (thrown + called).map { Triple(source, index + 1, it) }.toList()
            }
        }
        val unlisted = found.filterNot { (source, _, _) -> source.path in exceptions }
            .map { (source, line, message) -> "${source.location(line)}: $message" }
        val paths = found.map { it.first.path }.toSet()
        val staleEntries = exceptions.filterNot { it in paths }
            .map { stale(it, "throws only typed errors now, remove it from the typed throw exceptions") }
        return unlisted + staleEntries
    }
}

object EnglishText {

    private val spanishLetters = Regex("[ñÑ¿¡áéíóúÁÉÍÓÚ]")
    private val spanishWords = Regex("""(?<![\w-])(del|los|las|una|para|con|que|fallida|fallido|está|fichero|ficheros|carpeta|rama|de la|en el)(?![\w-])""")

    fun isSpanish(text: String): Boolean = spanishLetters.containsMatchIn(text) || spanishWords.containsMatchIn(text)

    fun violations(tree: SourceTree, exemptFolders: Set<String>, exceptions: Map<String, Map<String, String>>): List<String> {
        val checked = tree.kotlinSources.filter { it.isProduction || it.sourceSet == "testFixtures" }
            .filterNot { source -> exemptFolders.any { source.path.startsWith("$it/") } }
        val found = checked.flatMap { source -> source.scanned.literals.filter { isSpanish(it.text) }.map { source to it } }
        val unlisted = found.filterNot { (source, literal) -> literal.text in exceptions[source.path].orEmpty() }
            .map { (source, literal) -> "${source.location(literal.line)}: Spanish text in \"${literal.text}\"; code text is written in English" }
        val foundPairs = found.map { (source, literal) -> source.path to literal.text }.toSet()
        val staleEntries = exceptions.flatMap { (path, literals) -> literals.keys.map { path to it } }
            .filterNot { it in foundPairs }
            .map { (path, literal) -> stale(path, "no longer has \"$literal\", remove it from the English text exceptions") }
        return unlisted + staleEntries
    }
}

object LegacyFileManagerFake {

    private const val FAKE = "FakeFileManager"
    private val reference = Regex("""\b$FAKE\b""")

    fun users(tree: SourceTree): List<String> = tree.kotlinSources
        .filter { !it.isProduction && it.fileName != "$FAKE.kt" }
        .filter { source -> source.scanned.code.any { reference.containsMatchIn(it) } }
        .map { it.path }

    fun violations(tree: SourceTree, cap: Int): List<String> {
        val count = users(tree).size
        return when {
            count > cap -> listOf("$count test files use $FAKE, over its cap of $cap; new tests use InMemoryFileManager")
            count < cap -> listOf("$count test files use $FAKE, lower its cap from $cap to $count")
            else -> emptyList()
        }
    }
}

object AtomicMoves {

    const val HELPER = "core/src/main/kotlin/dev/taxilane/infrastructure/AtomicWrite.kt"
    private val atomicMove = Regex("""\bATOMIC_MOVE\b""")

    fun violations(tree: SourceTree): List<String> = tree.kotlinSources
        .filter { it.isProduction && it.path != HELPER }
        .flatMap { source ->
            source.scanned.code.withIndex()
                .filter { (_, code) -> atomicMove.containsMatchIn(code) }
                .map { (index, _) -> "${source.location(index + 1)}: moves a file atomically by hand; use writeAtomically or moveAtomically from AtomicWrite.kt" }
        }
}

object AgentDetectorConstruction {

    private const val DETECTOR = "DetectRunningAgentsUseCase"
    private const val ENGINE = "$PROJECT_PACKAGE.engine"
    private val construction = Regex("""(?<!\w)(?<!class )$DETECTOR\s*\(|::$DETECTOR\b""")

    fun violations(tree: SourceTree): List<String> = tree.kotlinSources
        .filter { it.isProduction && it.packageName != ENGINE && !it.packageName.startsWith("$ENGINE.") }
        .flatMap { source ->
            source.scanned.code.withIndex()
                .filter { (_, code) -> construction.containsMatchIn(code) }
                .map { (index, _) -> "${source.location(index + 1)}: constructs $DETECTOR; use the engine's detectRunningAgents, which knows every runner" }
        }
}

object CliClock {

    private const val CLI_SOURCES = "cli/src/main/"
    private val wallClock = Regex("""\bcurrentTimeMillis\b""")

    fun violations(tree: SourceTree): List<String> = tree.kotlinSources
        .filter { it.isProduction && it.path.startsWith(CLI_SOURCES) }
        .flatMap { source ->
            source.scanned.code.withIndex()
                .filter { (_, code) -> wallClock.containsMatchIn(code) }
                .map { (index, _) -> "${source.location(index + 1)}: reads the system clock in milliseconds, which can be set back; measure elapsed time with a TimeSource" }
        }
}
