package dev.taxilane.ui.machine

import dev.taxilane.domain.model.ResourceKind
import dev.taxilane.domain.model.SlotAmount
import java.time.Instant

enum class MachineResource { GRADLE_DAEMONS, ANDROID_EMULATORS, IOS_SIMULATORS, XCODE_DERIVED_DATA, MAVEN_DAEMONS, COMPOSE_PROJECTS, DESKTOP_TURN, PHYSICAL_DEVICES, BUILD_SLOTS }

data class MachineSummary(
    val count: Int,
    val bytes: Long? = null,
    val poolInUse: Int? = null,
    val poolLimit: Int? = null,
    val slotsInUse: SlotAmount? = null,
    val poolHeldByBuilds: Boolean = false,
    val calculating: Boolean = false,
    val quotaBytes: Long? = null,
    val quotaAutomatic: Boolean = false,
    val holder: String? = null,
    val held: Int = 0,
)

sealed interface PoolNoticeContent {
    data class Released(val kind: ResourceKind, val released: String, val forWorktree: String) : PoolNoticeContent
    data class Trimmed(val count: Int, val limit: Int?, val trims: Int, val lastAt: Instant) : PoolNoticeContent
}

data class PoolNotice(val id: Long, val resource: MachineResource, val content: PoolNoticeContent)

sealed interface MachineLoad<out T> {
    data object Loading : MachineLoad<Nothing>
    data object Unavailable : MachineLoad<Nothing>
    data class Loaded<T>(val value: T) : MachineLoad<T>
}

fun poolKindOf(resource: MachineResource): ResourceKind? = when (resource) {
    MachineResource.GRADLE_DAEMONS -> ResourceKind.GRADLE_DAEMON
    MachineResource.ANDROID_EMULATORS -> ResourceKind.EMULATOR
    MachineResource.IOS_SIMULATORS -> ResourceKind.IOS_SIMULATOR
    MachineResource.XCODE_DERIVED_DATA -> null
    MachineResource.MAVEN_DAEMONS -> null
    MachineResource.COMPOSE_PROJECTS -> null
    MachineResource.DESKTOP_TURN -> null
    MachineResource.PHYSICAL_DEVICES -> null
    MachineResource.BUILD_SLOTS -> null
}
