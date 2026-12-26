package dev.taxilane.architecture

import kotlin.test.Test
import kotlin.test.assertEquals

class DiscardedFailuresTest {

    private val path = "core/src/main/kotlin/dev/taxilane/domain/usecase/CloseUseCase.kt"

    private fun source(vararg lines: String, at: String = path): KotlinSource =
        KotlinSource(at, "core", "main", lines.joinToString("\n", postfix = "\n"))

    private fun tree(vararg sources: KotlinSource): SourceTree = SourceTree(sources.toList(), emptyList())

    private fun discards(vararg lines: String): List<Int> = DiscardedFailures.discards(source(*lines))

    @Test
    fun `a call as a function's only statement is reported`() {
        val subject = source("fun beforeRemoving(path: String) {", "    runSuspendCatching { recordRemoval(path) }", "}")

        assertEquals(
            listOf("$path:2: discards the result of runSuspendCatching; handle its failure"),
            DiscardedFailures.violations(tree(subject), emptyMap()),
        )
    }

    @Test
    fun `a call among other statements is reported`() {
        assertEquals(listOf(3), discards("fun f() {", "    val root = find() ?: return", "    runSuspendCatching {", "        store.save(root)", "    }", "    done()", "}"))
        assertEquals(listOf(3), discards("fun f(", ") {", "    if (stale) runSuspendCatching(steps)", "}"))
        assertEquals(listOf(2), discards("fun f() = run {", "    runSuspendCatching { store.save() }", "    result", "}"))
    }

    @Test
    fun `a call in a block without a value is reported`() {
        assertEquals(listOf(2), discards("fun f() {", "    paths.forEach { runSuspendCatching { delete(it) } }", "}"))
        assertEquals(listOf(2), discards("fun f() {", "    paths.forEach { path -> runSuspendCatching { delete(path) } }", "}"))
        assertEquals(listOf(4), discards("fun f() {", "    try {", "    } catch (error: Exception) {", "        runSuspendCatching { delete() }", "    }", "}"))
    }

    @Test
    fun `a result that is returned, assigned or passed is not reported`() {
        assertEquals(emptyList(), discards("fun f() = runSuspendCatching { load() }"))
        assertEquals(emptyList(), discards("fun f(): Result<Unit> =", "    runSuspendCatching { load() }"))
        assertEquals(emptyList(), discards("fun f(): Result<Unit> {", "    val loaded = runSuspendCatching { load() }", "    use(loaded, runSuspendCatching { load() })", "    return runSuspendCatching { load() }", "}"))
        assertEquals(emptyList(), discards("fun f() {", "    val loaded = if (cached) runSuspendCatching { read() } else runSuspendCatching { load() }", "}"))
    }

    @Test
    fun `a result something is called on is not reported`() {
        assertEquals(emptyList(), discards("fun f() {", "    runSuspendCatching { load() }", "        .onFailure { report(it) }", "    runSuspendCatching { load() }.getOrElse { throw it }", "}"))
    }

    @Test
    fun `a result that is the value of a lambda or a branch is not reported`() {
        assertEquals(emptyList(), discards("fun f() {", "    val all = paths.map { path -> runSuspendCatching { load(path) } }", "    val one = path?.let { runSuspendCatching { load(it) } }", "}"))
        assertEquals(emptyList(), discards("fun f() = when (target) {", "    is Found -> runSuspendCatching { load() }", "    else -> null", "}"))
    }

    @Test
    fun `imports, strings, labels and other layers are not reported`() {
        assertEquals(emptyList(), discards("import dev.taxilane.domain.model.runSuspendCatching", "fun f() = runSuspendCatching {", "    if (x) return@runSuspendCatching null", "    log(\"runSuspendCatching { }\")", "}"))
        val elsewhere = source("fun f() {", "    runSuspendCatching { save() }", "}", at = "core/src/main/kotlin/dev/taxilane/infrastructure/Store.kt")
        assertEquals(emptyList(), DiscardedFailures.violations(tree(elsewhere), emptyMap()))
    }

    @Test
    fun `an exception must match the count exactly`() {
        val subject = source("fun f() {", "    runSuspendCatching { one() }", "    runSuspendCatching { two() }", "}")
        fun violations(count: Int) = DiscardedFailures.violations(tree(subject), mapOf(path to count))

        assertEquals(emptyList(), violations(2))
        assertEquals(listOf("$path: discards 2 failures, over its listed 1"), violations(1))
        assertEquals(listOf("$path: discards 2 failures, lower its entry from 3 to 2"), violations(3))
        assertEquals(
            listOf("$path: no longer discards a failure, remove it from the discarded failure exceptions"),
            DiscardedFailures.violations(tree(source("fun f() = 1")), mapOf(path to 1)),
        )
    }
}
