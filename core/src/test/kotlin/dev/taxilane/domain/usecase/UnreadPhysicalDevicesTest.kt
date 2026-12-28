package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeDeviceWaitQueue
import dev.taxilane.domain.FakeEnvironmentStateStore
import dev.taxilane.domain.FakePhysicalDeviceInventoryStore
import dev.taxilane.domain.FakePhysicalDeviceLeaseStore
import dev.taxilane.domain.FakePhysicalDevices
import dev.taxilane.domain.FakeProcessLiveness
import dev.taxilane.domain.model.DeviceBlock
import dev.taxilane.domain.model.DeviceConnection
import dev.taxilane.domain.model.DevicePlatform
import dev.taxilane.domain.model.DeviceReadProblem
import dev.taxilane.domain.model.DeviceRequest
import dev.taxilane.domain.model.PhysicalDevice
import dev.taxilane.domain.model.PhysicalDeviceLease
import dev.taxilane.domain.model.PhysicalDeviceListing
import dev.taxilane.domain.model.RecordedDevice
import dev.taxilane.domain.model.WorktreeError
import kotlinx.coroutines.test.runTest
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UnreadPhysicalDevicesTest {

    private val repository = "/home/dev/projects/main-repo"
    private val now: Instant = Instant.parse("2026-01-05T14:00:00Z")
    private val registered = mutableListOf<String>()
    private val devices = FakePhysicalDevices()
    private val inventory = FakePhysicalDeviceInventoryStore()
    private val leases = FakePhysicalDeviceLeaseStore()
    private val ledger = PhysicalDeviceLedger(
        sources = listOf(devices),
        inventory = inventory,
        leases = leases,
        stateStore = FakeEnvironmentStateStore(),
        waitQueue = FakeDeviceWaitQueue(),
        liveness = FakeProcessLiveness(),
        adminDirectoryOf = { path -> admin(path.substringAfterLast('/')) },
        knownRepositories = { registered },
        repositoryOf = { path -> repository.takeUnless { path.endsWith("/unresolved") } },
        leaseDuration = { Duration.ofMinutes(20) },
        clock = { now },
        sleep = {},
    )
    private val read = ReadPhysicalDevicesUseCase(ledger)
    private val acquire = AcquirePhysicalDeviceUseCase(ledger)

    private val pixel = PhysicalDevice(DevicePlatform.ANDROID, "3A281FDJH000AB", "3A281FDJH000AB", DeviceConnection.USB, name = "Pixel 8")
    private val a55 = PhysicalDevice(DevicePlatform.ANDROID, "R5CT10ABCDE", "R5CT10ABCDE", DeviceConnection.USB, name = "Galaxy A55 5G")
    private val iphone = PhysicalDevice(DevicePlatform.IOS, "00008150-000A1B2C3D4E5F60", "00008150-000A1B2C3D4E5F60", DeviceConnection.USB, name = "Test iPhone")
    private val android = DeviceRequest(DevicePlatform.ANDROID)

    private fun worktree(id: String) = "/home/dev/projects/worktrees/$id"

    private fun admin(id: String) = "$repository/.git/worktrees/$id"

    private fun connect(vararg connected: PhysicalDevice) {
        devices.connected = connected.toList()
    }

    private fun recorded(device: PhysicalDevice) = RecordedDevice(device.id, device.platform, name = device.name, lastSeen = now.toEpochMilli())

    private fun holding(id: String, device: PhysicalDevice, acquiredAgo: Duration) {
        val at = (now - acquiredAgo).toEpochMilli()
        leases.leases = leases.leases.copy(leases = leases.leases.leases + PhysicalDeviceLease(device.id, device.platform, admin(id), worktree(id), at, at))
    }

    private val sdkNotFound = mapOf(DevicePlatform.ANDROID to DeviceReadProblem.SDK_NOT_FOUND)

    @Test
    fun `devices are looked for in the folders given and, as a last resort, in every registered project`() = runTest {
        registered += listOf("/home/dev/projects/other-repo", repository)

        read(listOf(repository))
        read.ifAnyHeld(listOf(repository))
        read(emptyList())

        assertEquals(listOf(listOf(repository), emptyList()), devices.asked.toList())
        assertEquals(listOf(registered.toList(), registered.toList()), devices.lastResorts.toList())
    }

    @Test
    fun `acquiring and the worktree's environment look in the worktree and its repository`() = runTest {
        inventory.devices = listOf(recorded(a55))
        connect(a55)

        acquire(worktree("TASK-1"), android).getOrThrow()
        ledger.variablesFor(worktree("TASK-1"))
        ledger.connectedAndroidSerial(worktree("TASK-1"))
        ledger.connectedAndroidSerial("/home/dev/unresolved")

        assertEquals(List(3) { listOf(worktree("TASK-1"), repository) }, devices.asked)
        assertEquals(listOf(emptyList(), listOf(worktree("TASK-1")), listOf(worktree("TASK-1"))), devices.lastResorts)
    }

    @Test
    fun `a worktree whose repository can't be resolved still looks in itself, the holders' worktrees and the registered projects`() = runTest {
        registered += repository
        inventory.devices = listOf(recorded(a55))
        holding("unresolved", a55, Duration.ofMinutes(1))

        ledger.variablesFor(worktree("unresolved"))

        assertEquals(listOf(listOf(worktree("unresolved"))), devices.asked)
        assertEquals(listOf(listOf(worktree("unresolved"), repository)), devices.lastResorts)
    }

    @Test
    fun `a held device of a platform that couldn't be read keeps its lease with an unknown connection`() = runTest {
        inventory.devices = listOf(recorded(a55), recorded(iphone))
        holding("TASK-1", a55, Duration.ofHours(2))
        holding("TASK-2", iphone, Duration.ofMinutes(1))
        devices.listing = PhysicalDeviceListing(unread = sdkNotFound)

        val state = read(emptyList()).getOrThrow()

        val android = state.devices.first { it.device.id == a55.id }
        assertEquals(DeviceReadProblem.SDK_NOT_FOUND, android.connectionProblem)
        assertEquals(DeviceReadProblem.SDK_NOT_FOUND, android.holder?.connectionProblem)
        assertNull(android.holder?.connectionKnown)
        val ios = state.devices.first { it.device.id == iphone.id }
        assertNull(ios.connectionProblem)
        assertEquals(false, ios.holder?.connectionKnown)
        assertEquals(sdkNotFound, state.unread)
        assertEquals(2, leases.leases.leases.size)
    }

    @Test
    fun `a device that is listed has a known connection even when its platform reports a problem`() = runTest {
        inventory.devices = listOf(recorded(a55))
        holding("TASK-1", a55, Duration.ofMinutes(1))
        devices.listing = PhysicalDeviceListing(listOf(a55), unread = sdkNotFound)

        val held = read(emptyList()).getOrThrow().devices.single().holder

        assertNull(held?.connectionProblem)
        assertEquals(true, held?.connectionKnown)
    }

    @Test
    fun `a device of a platform that couldn't be read isn't acquired, taken over or called disconnected`() = runTest {
        inventory.devices = listOf(recorded(a55), recorded(pixel))
        holding("TASK-1", pixel, Duration.ofHours(2))
        devices.listing = PhysicalDeviceListing(unread = mapOf(DevicePlatform.ANDROID to DeviceReadProblem.TOOL_FAILED))

        val error = assertFailsWith<WorktreeError.PhysicalDeviceUnavailable> { acquire(worktree("TASK-2"), android).getOrThrow() }

        assertEquals(listOf(DeviceBlock.Unread(recorded(a55), DeviceReadProblem.TOOL_FAILED)), error.blocks.filterNot { it is DeviceBlock.Held })
        assertEquals(DeviceReadProblem.TOOL_FAILED, error.blocks.filterIsInstance<DeviceBlock.Held>().single().device.connectionProblem)
        assertTrue("Galaxy A55 5G's connection couldn't be read: adb failed" in error.message, error.message)
        assertTrue("connection unknown: adb failed" in error.message && "disconnected" !in error.message && "connect it" !in error.message, error.message)
        assertEquals(admin("TASK-1"), leases.leases.leases.single().adminDirectory)
    }

    @Test
    fun `a failure that only an unread platform explains says what to fix instead of offering to wait`() = runTest {
        inventory.devices = listOf(recorded(a55))
        devices.listing = PhysicalDeviceListing(unread = sdkNotFound)
        val noSdk = assertFailsWith<WorktreeError.PhysicalDeviceUnavailable> { acquire(worktree("TASK-1"), android).getOrThrow() }
        devices.listing = PhysicalDeviceListing(unread = mapOf(DevicePlatform.ANDROID to DeviceReadProblem.TOOL_FAILED))
        val adbFailed = assertFailsWith<WorktreeError.PhysicalDeviceUnavailable> { acquire(worktree("TASK-1"), android).getOrThrow() }
        connect()
        devices.listing = PhysicalDeviceListing()
        val unplugged = assertFailsWith<WorktreeError.PhysicalDeviceUnavailable> { acquire(worktree("TASK-1"), android).getOrThrow() }

        assertTrue(noSdk.message.endsWith("Android SDK not found. Set ANDROID_HOME, or sdk.dir in the repository's local.properties"), noSdk.message)
        assertTrue(adbFailed.message.endsWith("adb failed. Check that adb runs"), adbFailed.message)
        assertTrue(unplugged.message.endsWith(". Wait for one with --wait"), unplugged.message)
    }
}
