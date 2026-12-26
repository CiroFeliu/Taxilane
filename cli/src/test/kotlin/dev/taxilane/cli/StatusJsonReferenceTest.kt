package dev.taxilane.cli

import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AgentStateSource
import dev.taxilane.domain.model.Divergence
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.Worktree
import dev.taxilane.domain.model.WorktreeOrigin
import dev.taxilane.domain.model.WorktreeStatus
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Path
import kotlin.io.path.readLines
import kotlin.test.Test
import kotlin.test.assertEquals

class StatusJsonReferenceTest {

    private val guides = listOf("docs/guide/cli.md", "docs/guide/cli.es.md")

    private val entry = WorktreeEntry(
        Worktree("/w", "feature/TASK-1"),
        WorktreeStatus(uncommittedChanges = 0, upstream = null, mainBranch = Divergence(0, 0), lastCommitAt = null),
        origin = null,
        statusProblem = "git failed",
    )

    private val output: JsonObject = statusJson("/repo", "main", listOf(entry), agentsProblem = "ps failed")

    private val worktree: JsonObject = output.getValue("worktrees").jsonArray.single().jsonObject

    @Test
    fun `every field of status json has a row in each guide's reference`() {
        val fields = output.keys.filter { it != "worktrees" } +
            worktree.keys +
            worktree.getValue("status").jsonObject.keys.map { "status.$it" }

        forEachGuide { guide, rows ->
            val named = rows.keys.flatMap(::codeSpans).toSet()
            assertEquals(emptyList(), fields.filter { it !in named }, "fields missing from the status --json reference in $guide")
        }
    }

    @Test
    fun `the agents row names every field, state and state source an agent can have`() {
        val agentFields = agentJson(RunningAgent("claude")).keys
        val states = AgentState.entries.map { it.name.lowercase() }
        val sources = AgentStateSource.entries.mapNotNull { source ->
            agentJson(RunningAgent("claude", stateSource = source)).getValue("stateSource").jsonPrimitive.content
        }

        forEachGuide { guide, rows ->
            val named = codeSpans(rows.getValue("`agents`"))
            assertEquals(emptyList(), (agentFields + states + sources).filter { it !in named }, "agents row of $guide")
        }
    }

    @Test
    fun `the origin row names every origin`() {
        forEachGuide { guide, rows ->
            val named = codeSpans(rows.getValue("`origin`"))
            assertEquals(emptyList(), WorktreeOrigin.entries.map { it.label }.filter { it !in named }, "origin row of $guide")
        }
    }

    private fun forEachGuide(check: (String, Map<String, String>) -> Unit) {
        guides.forEach { guide -> check(guide, referenceRows(Path.of("").toAbsolutePath().parent.resolve(guide).readLines())) }
    }

    private fun referenceRows(lines: List<String>): Map<String, String> {
        val anchor = lines.indexOfFirst { it.startsWith("| `agents` |") }
        val start = (anchor downTo 0).first { !lines[it].startsWith("|") } + 1
        val end = (anchor until lines.size).firstOrNull { !lines[it].startsWith("|") } ?: lines.size
        return lines.subList(start, end).drop(2).associate { row ->
            val cells = row.removePrefix("|").split(" | ", limit = 2)
            cells.first().trim() to cells.last()
        }
    }

    private fun codeSpans(text: String): Set<String> = Regex("`([^`]+)`").findAll(text).map { it.groupValues[1] }.toSet()
}
