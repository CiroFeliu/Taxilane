package dev.taxilane.cli

import dev.taxilane.domain.FakeAppleSimulators
import dev.taxilane.domain.FakeDerivedDataSource
import dev.taxilane.domain.FakeDeviceWaitQueue
import dev.taxilane.domain.FakeEnvironmentStateStore
import dev.taxilane.domain.FakeGradleDaemonSource
import dev.taxilane.domain.FakeHerdrConfigSource
import dev.taxilane.domain.FakeKmpTestWiring
import dev.taxilane.domain.FakeMachineCapacity
import dev.taxilane.domain.FakePhysicalDeviceInventoryStore
import dev.taxilane.domain.FakePhysicalDeviceLeaseStore
import dev.taxilane.domain.FakePortProbe
import dev.taxilane.domain.FakeProcessLiveness
import dev.taxilane.domain.FakeProjectRepository
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeResourceLimitsRepository
import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.ScriptedShellCommandExecutor
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.model.DeviceLeases
import dev.taxilane.domain.model.DevicePlatform
import dev.taxilane.domain.model.PhysicalDeviceLease
import dev.taxilane.domain.model.Project
import dev.taxilane.domain.model.ProjectConfig
import dev.taxilane.domain.model.RecordedDevice
import dev.taxilane.domain.model.ResourceSettings
import dev.taxilane.domain.model.RunnerId
import dev.taxilane.engine.TaxilaneEngine
import dev.taxilane.engine.fakeEngineOptions
import dev.taxilane.infrastructure.LocalAndroidSdk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource

class AndroidSdkAnyFolderTest {

    private val home = "/home/dev"
    private val base = "$home/projects/main-repo"
    private val common = "$base/.git"
    private val task = "$home/projects/worktrees/TASK-1"
    private val admin = "$common/worktrees/TASK-1"
    private val sdkRoot = "/opt/android-sdk"
    private val adb = "$sdkRoot/platform-tools/adb"
    private val serial = "R5CT10ABCDE"
    private var now = Instant.parse("2026-01-05T14:00:00Z")

    private val porcelain = """
        worktree $base
        HEAD 1111111111111111111111111111111111111111
        branch refs/heads/main

        worktree $task
        HEAD 2222222222222222222222222222222222222222
        branch refs/heads/feature/TASK-1
    """.trimIndent()

    private val out = StringBuilder()
    private val err = StringBuilder()
    private val files = InMemoryFileManager().apply {
        createDirectory("$base/app")
        createDirectory(task)
        writeText("$base/local.properties", "sdk.dir=$sdkRoot\n")
        writeText("$sdkRoot/emulator/emulator", "")
    }
    private val project = Project("main", "main-repo", ProjectConfig(baseRepositoryPath = base, worktreesRoot = "$home/projects/worktrees", secretFiles = emptyList()))
    private val projects = FakeProjectRepository()

    private val executor = object : ScriptedShellCommandExecutor() {
        var deviceListings = 0
        var adbFails = false

        override suspend fun respond(command: List<String>, workingDirectory: String?): CommandResult = when {
            command == listOf(adb, "devices", "-l") -> CommandResult(command, if (adbFails) 1 else 0, "List of devices attached\n$serial device usb:1-1 model:SM_A556B\n", "").also { deviceListings++ }
            command.first() == adb -> CommandResult(command, 0, "[ro.serialno]: [$serial]\n[ro.product.model]: [SM-A556B]\n", "")
            workingDirectory?.startsWith("$home/projects") != true -> CommandResult(command, 128, "", "not a git repository")
            else -> CommandResult(command, 0, gitOutput(command, if (workingDirectory.startsWith(task)) task else base), "")
        }
    }

    private fun gitOutput(command: List<String>, worktree: String): String = when {
        command.take(3) == listOf("git", "worktree", "list") -> porcelain
        "--show-toplevel" in command -> "$worktree\n"
        "--git-dir" in command -> "${if (worktree == task) admin else common}\n$common\n"
        "--git-common-dir" in command -> "$common\n"
        else -> ""
    }

    private val iphoneId = "ios:00008150-000A1B2C3D4E5F60"
    private val inventory = FakePhysicalDeviceInventoryStore(listOf(RecordedDevice("android:$serial", DevicePlatform.ANDROID, alias = "A55", lastSeen = 0)))
    private val leases = FakePhysicalDeviceLeaseStore(
        DeviceLeases(listOf(PhysicalDeviceLease("android:$serial", DevicePlatform.ANDROID, admin, task, now.toEpochMilli(), now.toEpochMilli()))),
    )

    private fun alsoHoldingAnIphone() {
        inventory.devices += RecordedDevice(iphoneId, DevicePlatform.IOS, alias = "iPhone", lastSeen = 0)
        leases.leases = leases.leases.copy(leases = leases.leases.leases + PhysicalDeviceLease(iphoneId, DevicePlatform.IOS, admin, task, now.toEpochMilli(), now.toEpochMilli()))
    }

    private val engine by lazy {
        TaxilaneEngine(
            cliEnginePorts(
                executor = executor,
                fileManager = files,
                projectRepository = projects,
                provisioningSource = FakeRepositoryProvisioningSource(),
                gradleDaemons = FakeGradleDaemonSource(),
                gradleUserHome = "$home/.gradle",
                environmentStateStore = FakeEnvironmentStateStore(),
                portProbe = FakePortProbe(),
                androidSdk = LocalAndroidSdk(executor, files, { null }, home, "Mac OS X", Files.createTempDirectory("sdk-any-folder")),
                appleSimulators = FakeAppleSimulators(),
                kmpTestWiring = FakeKmpTestWiring(),
                resourceLimits = FakeResourceLimitsRepository(ResourceSettings(leaseMinutes = 20)),
                machineCapacity = FakeMachineCapacity(),
                derivedData = FakeDerivedDataSource(),
                herdrConfig = FakeHerdrConfigSource(),
                environment = hostEnvironment(),
                deviceWaitQueue = FakeDeviceWaitQueue(),
                processLiveness = FakeProcessLiveness(),
                deviceInventory = inventory,
                deviceLeases = leases,
            ),
            fakeEngineOptions(clock = { now }, pauseWhileWaiting = { now += it }),
        )
    }

    private fun text(workingDirectory: String, vararg args: String, exitCode: Int = 0): List<String> {
        out.clear()
        err.clear()
        val cli = TaxilaneCli(engine = engine, workingDirectory = workingDirectory, out = out, err = err, canonicalPath = { it.trimEnd('/') }, environment = hostEnvironment())
        assertEquals(exitCode, cli.run(args.toList()), err.toString())
        return out.lines().filter { it.isNotEmpty() }
    }

    private fun run(workingDirectory: String, vararg args: String): JsonObject = Json.parseToJsonElement(text(workingDirectory, *args).single()).jsonObject

    private fun heldDevice(status: JsonObject): JsonObject =
        status.getValue("worktrees").jsonArray.map { it.jsonObject }.single { it.getValue("path").jsonPrimitive.content == task }
            .getValue("devices").jsonObject.getValue("android").jsonObject

    private fun connection(status: JsonObject): Pair<JsonElement?, JsonElement?> = heldDevice(status).let { it["connected"] to it["connectionProblem"] }

    private val connected = JsonPrimitive(true) to JsonNull

    @Test
    fun `status finds the SDK of the repository's local properties from its folder, a subfolder and outside`() {
        assertEquals(connected, connection(run(base, "status", "--json")))
        assertEquals(connected, connection(run("$base/app", "status", "--json")))
        assertEquals(connected, connection(run(task, "status", "--json")))
        assertEquals(connected, connection(run(home, "status", "--json", base)))
    }

    @Test
    fun `status of every project and the device commands find a registered project's SDK from outside`() {
        projects.save(project)

        val all = run(home, "status", "--all", "--json").getValue("projects").jsonArray.single().jsonObject
        assertEquals(connected, connection(all))

        val listed = text(home, "device", "list").single()
        assertTrue(listed.startsWith("A55 (android:$serial)") && "USB" in listed && "disconnected" !in listed, listed)
    }

    @Test
    fun `an SDK declared only in the holder's worktree is found from the worktree and from its repository`() {
        files.deleteFile("$base/local.properties")
        files.writeText("$task/local.properties", "sdk.dir=$sdkRoot\n")

        assertEquals(connected, connection(run(base, "status", "--json")))
        assertEquals(connected, connection(run(home, "status", "--json", base)))
        assertTrue(text(task, "device", "status").first().let { it.startsWith("android: A55") && "serial $serial, USB" in it }, out.toString())
        assertTrue(text(task, "device", "list").single().startsWith("A55 (android:$serial)"), out.toString())
    }

    @Test
    fun `watching a repository from outside finds its SDK on every check`() {
        var checks = 0
        val clock = TestTimeSource()
        val reader = RepositoryStatusReader(engine, { error("not used") }, { RunnerId.HERDR })
        val output = WatchOutput(out) { millis ->
            clock += millis.milliseconds
            if (++checks == 2) throw CancellationException("enough checks")
        }

        runBlocking {
            try {
                StatusWatchCommand(reader, files, output, clock).run(listOf(WatchedRepository(null, project.config)), 5)
            } catch (_: CancellationException) {
                Unit
            }
        }

        val documents = out.lines().filter { it.isNotBlank() }.map { Json.parseToJsonElement(it).jsonObject }
        assertTrue(documents.isNotEmpty() && documents.all { connection(it) == connected }, out.toString())
        assertEquals(2, executor.deviceListings)
    }

    @Test
    fun `without an SDK anywhere the held device has an unknown connection in every output and the iPhone is disconnected`() {
        files.deleteFile("$base/local.properties")
        alsoHoldingAnIphone()
        val unknown = "connection unknown: Android SDK not found"

        val held = run(base, "status", "--json")
        assertEquals(JsonNull to JsonPrimitive("sdk-not-found"), connection(held))
        val worktree = text(base, "status").single { it.startsWith(task) }
        assertTrue("android-device(A55, $unknown)" in worktree && "ios-device(iPhone, disconnected)" in worktree, worktree)

        val status = text(task, "device", "status")
        assertTrue(status[0].startsWith("android: A55, $unknown, lease until") && status[1].startsWith("ios: iPhone, disconnected, lease until"), status.toString())
        val pool = text(base, "pool", "status")
        assertTrue(pool.any { it.startsWith("  A55 held by") && it.endsWith(", $unknown") } && pool.any { it.startsWith("  iPhone held by") && it.endsWith(", disconnected") }, pool.toString())
        val all = text(home, "device", "list", "--all")
        assertTrue(all.any { it.startsWith("A55 ") && "$unknown, last seen" in it } && all.any { it.startsWith("iPhone ") && "  disconnected, last seen" in it }, all.toString())
        assertEquals(2, all.size)
    }

    @Test
    fun `a failing adb gives a null connection and the problem in json, and only for Android`() {
        executor.adbFails = true
        alsoHoldingAnIphone()

        val status = run(task, "device", "status", "--json")
        val android = status.getValue("android").jsonObject.getValue("device").jsonObject
        assertEquals(JsonNull to JsonPrimitive("adb-failed"), android["connected"] to android["connectionProblem"])
        val ios = status.getValue("ios").jsonObject.getValue("device").jsonObject
        assertEquals(JsonPrimitive(false) to JsonNull, ios["connected"] to ios["connectionProblem"])

        text(base, "device", "list", "--all", "--json")
        val listed = Json.parseToJsonElement(out.toString()).jsonArray.map { it.jsonObject["connectionProblem"] }
        assertEquals(listOf(JsonPrimitive("adb-failed"), JsonNull), listed)
    }

    @Test
    fun `the list says Android couldn't be read instead of saying nothing is connected`() {
        files.deleteFile("$base/local.properties")

        assertEquals(listOf("Android devices couldn't be read: Android SDK not found"), text(base, "device", "list"))

        inventory.devices = listOf(RecordedDevice(iphoneId, DevicePlatform.IOS, alias = "iPhone", lastSeen = 0))
        leases.leases = DeviceLeases()
        assertEquals(listOf("no physical device connected"), text(base, "device", "list"))
    }

    @Test
    fun `acquiring a device that couldn't be read fails saying why, without asking to connect it`() {
        files.deleteFile("$base/local.properties")
        leases.leases = DeviceLeases()

        text(task, "device", "acquire", "--android", exitCode = 1)
        assertTrue("A55's connection couldn't be read: Android SDK not found. Set ANDROID_HOME" in err && "connect it" !in err && "--wait" !in err, err.toString())

        files.writeText("$base/local.properties", "sdk.dir=$sdkRoot\n")
        executor.adbFails = true
        text(task, "device", "acquire", "--android", "--wait", "--wait-timeout", "1", exitCode = 1)
        assertTrue("waiting for an Android device: 1st of 1 in line; A55's connection couldn't be read: adb failed" in err, err.toString())
    }
}
