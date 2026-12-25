package dev.taxilane.cli

import dev.taxilane.domain.model.Divergence
import dev.taxilane.domain.model.MergeForecast
import dev.taxilane.domain.model.OverlapPair
import dev.taxilane.domain.model.OverlapSkipReason
import dev.taxilane.domain.model.OverlapWorktree
import dev.taxilane.domain.model.OverlappingFile
import dev.taxilane.domain.model.SkippedWorktree
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeOverlap
import dev.taxilane.domain.model.WorktreeStatus
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.lang.reflect.Modifier
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.nameWithoutExtension
import kotlin.io.path.toPath
import kotlin.test.Test
import kotlin.test.assertEquals

class JsonContractTest {

    private val publishedClashes = mapOf(
        "multirepo" to setOf("agent", "failures"),
        "worktrees" to emptySet(),
    )

    private val families = mapOf(
        "multirepo" to JsonContract(MultirepoJsonSamples.byBuilder),
        "worktrees" to JsonContract(worktreeOutputs()),
    )

    private fun JsonObject.entries(list: String): List<JsonObject> = getValue(list).jsonArray.map { it.jsonObject }

    private fun worktreeOutputs(): Map<String, List<JsonObject>> {
        val first = OverlapWorktree("/wt/TASK-1", "feature/TASK-1", "develop")
        val second = OverlapWorktree("/wt/TASK-2", "feature/TASK-2", "develop")
        val pair = OverlapPair(first, second, MergeForecast.Failed("fatal: refusing to merge unrelated histories"))
        val overlap = WorktreeOverlap(
            listOf(OverlappingFile("core/Engine.kt", listOf(first, second), listOf(pair))),
            listOf(SkippedWorktree("/wt/TASK-3", "feature/TASK-3", OverlapSkipReason.NO_BASE)),
        )
        val status = WorktreeStatus(uncommittedChanges = 0, upstream = null, mainBranch = Divergence(0, 0), lastCommitAt = null)
        val statusOutput = statusJson("/repo", "develop", listOf(WorktreeEntry(Worktree("/wt/TASK-1", "feature/TASK-1"), status, origin = null, base = "develop")))
        val overlapOutput = overlapJson("/repo", "/wt/TASK-1", overlap)
        return mapOf(
            "status" to listOf(statusOutput) + statusOutput.entries("worktrees"),
            "overlap" to listOf(overlapOutput) + overlapOutput.entries("files").flatMap { it.entries("worktrees") } + overlapOutput.entries("skipped"),
            "base" to listOf(baseJson("/wt/TASK-1", "feature/TASK-1", "develop")),
        )
    }

    @Test
    fun `a field has one type across the json of related commands`() {
        families.forEach { (family, contract) ->
            assertEquals(publishedClashes.getValue(family), contract.clashes.keys, "fields whose type changes between the $family outputs: ${contract.clashes}")
        }
    }

    @Test
    fun `the worktree base prints is compared with the ones status and overlap list`() {
        val changed = buildJsonObject { putJsonObject("base") { put("branch", "develop") } }

        val clash = JsonContract(worktreeOutputs() + ("base" to listOf(changed))).clashes.getValue("base")

        assertEquals(mapOf("status" to setOf("string"), "overlap" to setOf("string"), "base" to setOf("object")), clash)
    }

    @Test
    fun `no sample hides the type of a field another output has`() {
        families.forEach { (family, contract) ->
            assertEquals(emptyMap(), contract.untypedNextToATyped, "fields to fill in the samples of the $family outputs")
        }
    }

    @Test
    fun `every json builder about a multirepo has a sample`() {
        val classes = MultirepoListCommand::class.java.run { getResource("$simpleName.class")!!.toURI().toPath().parent }
        val builders = classes.listDirectoryEntries("Multirepo*Kt.class")
            .flatMap { Class.forName("dev.taxilane.cli.${it.nameWithoutExtension}").declaredMethods.toList() }
            .filter { Modifier.isPublic(it.modifiers) && !it.isSynthetic && it.returnType == JsonObject::class.java }
            .map { it.name }

        assertEquals(builders.toSet(), MultirepoJsonSamples.byBuilder.keys)
    }

    @Test
    fun `the contract finds a field with two types in the same container at any depth and ignores null`() {
        fun repos(project: JsonPrimitive) = JsonArray(listOf(buildJsonObject { put("project", project) }))
        val listed = buildJsonObject {
            putJsonArray("multirepos") { add(buildJsonObject { put("repos", repos(JsonPrimitive("app"))) }) }
            putJsonObject("agent") { put("pid", 1) }
        }
        val shown = buildJsonObject {
            put("repos", repos(JsonPrimitive(true)))
            putJsonObject("agent") { put("pid", JsonNull) }
        }

        val contract = JsonContract(mapOf("list" to listOf(listed), "show" to listOf(shown)))

        assertEquals(mapOf("repos[].project" to mapOf("list" to setOf("string"), "show" to setOf("boolean"))), contract.clashes)
        assertEquals(mapOf("agent.pid" to setOf("show")), contract.untypedNextToATyped)
    }

    @Test
    fun `an empty list hides the type of its elements`() {
        val full = buildJsonObject { putJsonArray("removed") { add(buildJsonObject { put("path", "/w") }) } }
        val empty = buildJsonObject { putJsonArray("removed") {} }

        assertEquals(mapOf("removed[]" to setOf("clean")), JsonContract(mapOf("remove" to listOf(full), "clean" to listOf(empty))).untypedNextToATyped)
    }
}
