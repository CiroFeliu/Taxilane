package dev.taxilane.architecture

object HerdrConfigPath {

    const val RESOLVER = "core/src/main/kotlin/dev/taxilane/infrastructure/HerdrConfigFile.kt"
    private const val VARIABLE = "HERDR_CONFIG_PATH"
    private const val FILE = "config.toml"
    private const val FOLDER = "herdr"
    private const val NEIGHBOURING_LINES = 2
    private val separators = Regex("""[/\\]+""")

    fun violations(tree: SourceTree): List<String> = tree.kotlinSources
        .filter { it.isProduction && it.path != RESOLVER }
        .flatMap { source ->
            val literals = source.scanned.literals
            literals.filterIndexed { index, literal -> resolvesConfig(literal, literals.getOrNull(index - 1)) }
                .map { "${source.location(it.line)}: resolves Herdr's config path; take it from HerdrConfigSource.configPath()" }
        }

    private fun resolvesConfig(literal: SourceLiteral, previous: SourceLiteral?): Boolean {
        val segments = literal.segments()
        val folder = segments.getOrNull(segments.indexOf(FILE) - 1)
            ?: previous?.takeIf { literal.line - it.line <= NEIGHBOURING_LINES }?.segments()?.lastOrNull()
        return VARIABLE in segments || (FILE in segments && folder == FOLDER)
    }

    private fun SourceLiteral.segments(): List<String> = text.split(separators).filter { it.isNotEmpty() }
}
