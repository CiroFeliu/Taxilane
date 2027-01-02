package dev.taxilane.infrastructure

import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.model.DevicePlatform
import dev.taxilane.domain.model.DeviceReadProblem
import dev.taxilane.domain.model.PhysicalDeviceListing
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class AndroidSdkOutsideRepositoryTest {

    private val repository = "/home/dev/projects/main-repo"
    private val sdkRoot = "/opt/android-sdk"
    private val adb = "$sdkRoot/platform-tools/adb"

    private fun fixture(name: String): String = checkNotNull(javaClass.getResource("/devices/$name")) { name }.readText()

    private fun sdk(): LocalAndroidSdk {
        val files = InMemoryFileManager()
        files.writeText("$repository/local.properties", "sdk.dir=$sdkRoot\n")
        files.writeText("$sdkRoot/emulator/emulator", "")
        return LocalAndroidSdk(
            executor = FakeShellCommandExecutor { command ->
                when {
                    command == listOf(adb, "devices", "-l") -> FakeShellCommandExecutor.success(command, fixture("adb-devices-usb.txt"))
                    command.last() == "getprop" && command[2] == "R5CT10ABCDE" -> FakeShellCommandExecutor.success(command, fixture("getprop-a55.txt"))
                    else -> FakeShellCommandExecutor.failure(command)
                }
            },
            fileManager = files,
            environmentVariable = { null },
            userHome = "/home/dev",
            osName = "Mac OS X",
            logDirectory = Files.createTempDirectory("sdk-outside-repository"),
        )
    }

    @Test
    fun `a connected device is listed when the SDK is only in the local properties of a repository looked in`() = runTest {
        val alone = AdbPhysicalDevices(sdk()).list(listOf(repository))
        val amongOthers = AdbPhysicalDevices(sdk()).list(listOf("/home/dev/projects/other-repo", "$repository/"))

        assertEquals(listOf("R5CT10ABCDE"), alone.devices.map { it.identity })
        assertEquals(emptyMap(), alone.unread)
        assertEquals(alone.devices, amongOthers.devices)
    }

    @Test
    fun `without a repository that declares the SDK the Android devices are unread, not absent`() = runTest {
        val nowhere = AdbPhysicalDevices(sdk()).list(emptyList())
        val elsewhere = AdbPhysicalDevices(sdk()).list(listOf("/home/dev", "$repository/app"))

        assertEquals(PhysicalDeviceListing(unread = mapOf(DevicePlatform.ANDROID to DeviceReadProblem.SDK_NOT_FOUND)), nowhere)
        assertEquals(nowhere, elsewhere)
    }
}
