package dev.taxilane.cli

import dev.taxilane.domain.model.ComposeDownReport
import dev.taxilane.domain.model.ComposeLeftoversReport
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

data class CleanCandidateJson(val path: String, val branch: String?, val folderMissing: Boolean)

data class CleanKeptJson(val path: String, val agents: List<String>)

data class CleanSkippedJson(val path: String, val reason: String)

data class CleanFailureJson(val path: String, val message: String)

data class CleanJson(
    val dryRun: Boolean,
    val candidates: List<CleanCandidateJson> = emptyList(),
    val keptForAgents: List<CleanKeptJson> = emptyList(),
    val skipped: List<CleanSkippedJson> = emptyList(),
    val removed: List<String> = emptyList(),
    val deletedBranches: List<String> = emptyList(),
    val failures: List<CleanFailureJson> = emptyList(),
    val gradleDaemonsStopped: List<Long> = emptyList(),
    val mavenDaemonsStopped: List<Long> = emptyList(),
    val emulatorsStopped: List<String> = emptyList(),
    val simulatorsDeleted: List<String> = emptyList(),
    val avdsDeleted: List<String> = emptyList(),
    val derivedDataDeleted: List<String> = emptyList(),
    val avdPlan: AvdPlan = AvdPlan(),
    val composeDown: ComposeDownReport? = null,
    val composeResources: ComposeLeftoversReport? = null,
)

fun cleanJson(clean: CleanJson): JsonObject = buildJsonObject {
    put("dryRun", clean.dryRun)
    put(
        "candidates",
        buildJsonArray {
            clean.candidates.forEach {
                add(
                    buildJsonObject {
                        put("path", it.path)
                        put("branch", it.branch)
                        put("reason", if (it.folderMissing) "folder-missing" else "merged")
                    },
                )
            }
        },
    )
    put(
        "keptForAgents",
        buildJsonArray {
            clean.keptForAgents.forEach {
                add(
                    buildJsonObject {
                        put("path", it.path)
                        put("agents", strings(it.agents))
                    },
                )
            }
        },
    )
    put(
        "skipped",
        buildJsonArray {
            clean.skipped.forEach {
                add(
                    buildJsonObject {
                        put("path", it.path)
                        put("reason", it.reason)
                    },
                )
            }
        },
    )
    put("removed", strings(clean.removed))
    put("deletedBranches", strings(clean.deletedBranches))
    put("failures", failures(clean.failures))
    put("providers", providers(clean))
}

private fun providers(clean: CleanJson): JsonObject = buildJsonObject {
    put("gradleDaemonsStopped", numbers(clean.gradleDaemonsStopped))
    put("mavenDaemonsStopped", numbers(clean.mavenDaemonsStopped))
    put("emulatorsStopped", strings(clean.emulatorsStopped))
    put("simulatorsDeleted", strings(clean.simulatorsDeleted))
    put("avdsDeleted", strings(clean.avdsDeleted))
    put("derivedDataDeleted", strings(clean.derivedDataDeleted))
    put("avdsToDelete", strings(clean.avdPlan.copies))
    put("orphanedAvdsToDelete", strings(clean.avdPlan.orphans))
    put("emulatorsToStop", strings(clean.avdPlan.emulators))
    clean.composeDown?.let {
        put("composeProjectsDown", strings(it.takenDown))
        put("composeProjectsKept", keptComposeProjectsJson(it.kept))
    }
    clean.composeResources?.let { put("composeResources", composeLeftoversJson(it)) }
}

private fun failures(failures: List<CleanFailureJson>): JsonArray = buildJsonArray {
    failures.forEach {
        add(
            buildJsonObject {
                put("path", it.path)
                put("message", it.message)
            },
        )
    }
}
