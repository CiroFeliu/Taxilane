package dev.taxilane.cli

import dev.taxilane.domain.model.ComposeKeptReason
import dev.taxilane.domain.model.ComposeLeftoversReport
import dev.taxilane.domain.model.KeptComposeProject
import dev.taxilane.domain.usecase.ComposeTeardown
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun reportComposeTeardown(teardown: ComposeTeardown, kept: String, say: (String) -> Unit, warn: (String) -> Unit) {
    teardown.down?.let { down ->
        down.takenDown.forEach { say("took down Compose project $it") }
        down.kept.forEach { say("kept Compose project ${it.name}: ${it.reason.text}") }
        down.failures.forEach { warn("taxilane: couldn't take down Compose project ${it.name}: ${it.detail}") }
    }
    teardown.unavailable?.let { warn("taxilane: Docker isn't available ($it), so $kept") }
    teardown.resources?.let { reportComposeLeftovers(it, say, warn) }
}

internal fun reportComposeLeftovers(report: ComposeLeftoversReport, say: (String) -> Unit, warn: (String) -> Unit) {
    report.removed.forEach { say("removed ${it.kind.id} ${it.name}") }
    report.kept.forEach { say("kept ${it.kind.id} ${it.name}") }
    report.failures.forEach { warn("taxilane: couldn't remove ${it.resource.kind.id} ${it.resource.name}: ${it.detail}") }
}

internal fun JsonObjectBuilder.putComposeTeardown(compose: ComposeTeardown?) {
    val down = compose?.down
    val resources = compose?.resources
    put("composeProjectsDown", if (down == null) JsonNull else strings(down.takenDown))
    put("composeProjectsKept", if (down == null) JsonNull else keptComposeProjectsJson(down.kept))
    put("composeResources", if (resources == null) JsonNull else composeLeftoversJson(resources))
    put("composeUnavailable", compose?.unavailable)
}

internal fun keptComposeProjectsJson(kept: List<KeptComposeProject>): JsonArray = buildJsonArray {
    kept.forEach { project ->
        add(
            buildJsonObject {
                put("name", project.name)
                put("reason", project.reason.id)
            },
        )
    }
}

private val ComposeKeptReason.text: String
    get() = when (this) {
        ComposeKeptReason.ANOTHER_WORKTREE -> "another worktree still uses it"
        ComposeKeptReason.ANOTHER_REPOSITORY -> "another repository uses the same name"
    }

private val ComposeKeptReason.id: String
    get() = when (this) {
        ComposeKeptReason.ANOTHER_WORKTREE -> "another-worktree"
        ComposeKeptReason.ANOTHER_REPOSITORY -> "another-repository"
    }

internal const val REMOVED_WORKTREE_PROJECTS_HINT = "Run 'taxilane compose down' to take down the projects of removed worktrees."
