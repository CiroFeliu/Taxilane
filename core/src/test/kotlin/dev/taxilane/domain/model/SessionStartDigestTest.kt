package dev.taxilane.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionStartDigestTest {

    private val worktree = WorkflowContext(inMainCheckout = false, runnerAvailable = true, emulatorProvider = false, simulatorProvider = false)

    private val everyProvider = worktree.copy(
        emulatorProvider = true,
        simulatorProvider = true,
        composeProvider = true,
        desktopAppProvider = true,
        flutterProvider = true,
        customPools = listOf("db"),
        nodeProvider = true,
        nodeProject = NodeProject(NodePackageManager.PNPM, "pnpm-lock.yaml"),
        pythonProvider = true,
        pythonProject = PythonProject(PythonTool.UV),
        androidCliInstalled = true,
        agentDeviceInstalled = true,
    )

    private fun line(context: WorkflowContext, id: String): String? =
        WorkflowRules.sessionStartRules(context).singleOrNull { it.id == id }?.text

    private fun devices(context: WorkflowContext): String = checkNotNull(line(context, "resources.devices"))

    private fun dependencies(context: WorkflowContext): String = checkNotNull(line(context, "resources.dependencies"))

    @Test
    fun `every provider fits eleven lines with one devices line and one dependencies line`() {
        val lines = WorkflowRules.sessionStartLines(everyProvider)

        assertTrue(lines.size <= 11, lines.joinToString("\n"))
        val ids = WorkflowRules.sessionStartRules(everyProvider).map { it.id }
        assertEquals(1, ids.count { it == "resources.devices" })
        assertEquals(1, ids.count { it == "resources.dependencies" })
        listOf("resources.emulator", "resources.android-cli", "resources.agent-device", "resources.simulator", "resources.flutter", "resources.node", "resources.python").forEach {
            assertFalse(it in ids, it)
        }
    }

    @Test
    fun `the digests come before the other resource rules`() {
        val ids = WorkflowRules.sessionStartRules(everyProvider).map { it.id }

        assertEquals(ids.indexOf("parallel.messages") + 1, ids.indexOf("resources.devices"))
        assertEquals(ids.indexOf("resources.devices") + 1, ids.indexOf("resources.dependencies"))
        assertEquals(ids.indexOf("resources.dependencies") + 1, ids.indexOf("resources.custom-pools"))
    }

    @Test
    fun `the emulator part says to start it before every use, wait for a full pool and leave adb alone`() {
        val text = devices(worktree.copy(emulatorProvider = true))

        assertTrue("`taxilane emulator start` before every use" in text, text)
        assertTrue("may have been released" in text, text)
        assertTrue("`--wait` in the background when the pool is full" in text, text)
        assertTrue("never run `adb kill-server`" in text, text)
        assertTrue("don't pass -s, -e or -d to adb" in text, text)
        assertTrue(text.endsWith("see `taxilane guide resources`."), text)
        assertFalse("simulator" in text || "android`" in text || "flutter" in text, text)
    }

    @Test
    fun `only the simulator names neither the emulator nor adb nor android`() {
        val text = devices(worktree.copy(simulatorProvider = true))

        assertTrue(text.startsWith("Run `taxilane simulator start`"), text)
        assertTrue("`-destination \"id=\$IOS_SIMULATOR_UDID\"` to xcodebuild" in text, text)
        assertTrue("`--wait` in the background" in text, text)
        listOf("emulator", "adb", "android").forEach { assertFalse(it in text, it) }
    }

    @Test
    fun `both devices are started in one sentence`() {
        val text = devices(worktree.copy(emulatorProvider = true, simulatorProvider = true))

        assertTrue("`taxilane emulator start`" in text && "and `taxilane simulator start`" in text, text)
    }

    @Test
    fun `the android cli part asks for the device and no metrics while metrics are off`() {
        val text = devices(worktree.copy(emulatorProvider = true, androidCliInstalled = true))

        assertTrue("`--device \"\$ANDROID_SERIAL\"` to `android`" in text, text)
        assertTrue("pass `--no-metrics` to every `android` command" in text, text)
        assertTrue("never start emulators with `android emulator`" in text, text)
    }

    @Test
    fun `the android cli part says nothing about metrics once they are allowed`() {
        val text = devices(worktree.copy(emulatorProvider = true, androidCliInstalled = true, androidCliMetrics = true))

        assertTrue("`--device \"\$ANDROID_SERIAL\"` to `android`" in text, text)
        assertFalse("metrics" in text, text)
    }

    @Test
    fun `the android cli part needs the cli installed`() {
        assertFalse("android" in devices(worktree.copy(emulatorProvider = true)).replace("Android emulator", ""))
        assertNull(line(worktree.copy(androidCliInstalled = true), "resources.devices"))
    }

    @Test
    fun `the agent-device part passes the declared devices and forbids starting and stopping them`() {
        val both = devices(worktree.copy(emulatorProvider = true, simulatorProvider = true, agentDeviceInstalled = true))
        val android = devices(worktree.copy(emulatorProvider = true, agentDeviceInstalled = true))
        val ios = devices(worktree.copy(simulatorProvider = true, agentDeviceInstalled = true))

        assertTrue("`--platform android --serial \"\$ANDROID_SERIAL\"` or `--platform ios --udid \"\$IOS_SIMULATOR_UDID\"` to `agent-device open`" in both, both)
        assertTrue("`--serial \"\$ANDROID_SERIAL\"` to `agent-device open`" in android && "--udid" !in android, android)
        assertTrue("`--udid \"\$IOS_SIMULATOR_UDID\"` to `agent-device open`" in ios && "--serial" !in ios, ios)
        listOf(both, android, ios).forEach {
            assertTrue("never run `agent-device boot`, `agent-device shutdown` or `agent-device close --shutdown`" in it, it)
            assertTrue("never empty (`taxilane env` prints it)" in it, it)
            assertFalse("taxilane device acquire" in it || "TAXILANE_" in it, it)
        }
    }

    @Test
    fun `the agent-device part needs it installed and a device provider`() {
        assertFalse("agent-device" in devices(worktree.copy(emulatorProvider = true, simulatorProvider = true)))
        assertNull(line(worktree.copy(agentDeviceInstalled = true), "resources.devices"))
    }

    @Test
    fun `flutter with a device passes it with -d and never launches emulators`() {
        val text = devices(worktree.copy(emulatorProvider = true, flutterProvider = true))

        assertTrue("`-d \"\$ANDROID_SERIAL\"` to `flutter`" in text, text)
        assertFalse("IOS_SIMULATOR_UDID" in text, text)
        val both = devices(worktree.copy(emulatorProvider = true, simulatorProvider = true, flutterProvider = true))
        assertTrue("`-d \"\$ANDROID_SERIAL\"` or `-d \"\$IOS_SIMULATOR_UDID\"` to `flutter`" in both, both)
        val ios = devices(worktree.copy(simulatorProvider = true, flutterProvider = true))
        assertTrue("`-d \"\$IOS_SIMULATOR_UDID\"` to `flutter`" in ios && "ANDROID_SERIAL" !in ios, ios)
        assertTrue("never start emulators with `flutter emulators --launch`" in text, text)
    }

    @Test
    fun `flutter without a device only warns about launching emulators`() {
        val text = devices(worktree.copy(flutterProvider = true))

        assertEquals("Never start emulators with `flutter emulators --launch`; see `taxilane guide resources`.", text)
    }

    @Test
    fun `flutter with fvm names fvm flutter in both lines`() {
        val context = worktree.copy(emulatorProvider = true, flutterProvider = true, flutterUsesFvm = true)

        assertTrue("`-d \"\$ANDROID_SERIAL\"` to `fvm flutter`" in devices(context))
        assertTrue("`fvm flutter emulators --launch`" in devices(context))
        assertTrue("`fvm flutter pub get` after `pubspec.yaml` or `pubspec.lock` change" in dependencies(context))
    }

    @Test
    fun `the dependencies line names the manager and the tool`() {
        val text = dependencies(everyProvider)

        assertTrue("`pnpm install` after `package.json` or `pnpm-lock.yaml` change" in text, text)
        assertTrue("`uv sync` after `pyproject.toml` or `uv.lock` change" in text, text)
        assertTrue("`flutter pub get` after `pubspec.yaml` or `pubspec.lock` change" in text, text)
        assertTrue("never link or copy node_modules or .venv from another worktree" in text, text)
        assertTrue("`\${port}`" in text, text)
    }

    @Test
    fun `the dependencies line falls back to generic commands without a detected project`() {
        val text = dependencies(worktree.copy(nodeProvider = true, pythonProvider = true))

        assertTrue("the package manager's install after `package.json` or the lockfile change" in text, text)
        assertTrue("the repository's install command after its dependency files change" in text, text)
    }

    @Test
    fun `flutter alone has no folder or port advice`() {
        val text = dependencies(worktree.copy(flutterProvider = true))

        assertEquals("This worktree has its own dependencies: run `flutter pub get` after `pubspec.yaml` or `pubspec.lock` change.", text)
    }

    @Test
    fun `node alone names only node_modules`() {
        val text = dependencies(worktree.copy(nodeProvider = true))

        assertTrue("never link or copy node_modules from another worktree" in text, text)
        assertFalse(".venv" in text, text)
    }

    @Test
    fun `the digests come before the cleanup rule`() {
        val rules = WorkflowRules.sessionStartRules(worktree.copy(emulatorProvider = true)).map { it.id }

        assertTrue(rules.indexOf("resources.devices") < rules.indexOf("cleanup.ask"), rules.toString())
    }

    @Test
    fun `a backend session has neither digest`() {
        val backend = worktree.copy(composeProvider = true)

        assertNull(line(backend, "resources.devices"))
        assertNull(line(backend, "resources.dependencies"))
    }

    @Test
    fun `the guide keeps every grouped rule in full`() {
        val guide = WorkflowRules.rulesFor(everyProvider, WorkflowTopic.RESOURCES).applicable.associate { it.id to it.text }

        assertTrue("'adb start-server'" in guide.getValue("resources.emulator"))
        assertTrue("`android layout`" in guide.getValue("resources.android-cli"))
        assertTrue("TAXILANE_ANDROID_DEVICE_SERIAL" in guide.getValue("resources.agent-device"))
        assertTrue("xcodebuild -destination" in guide.getValue("resources.simulator"))
        assertTrue("`flutter drive`" in guide.getValue("resources.flutter"))
        assertTrue("`pnpm install`" in guide.getValue("resources.node"))
        assertTrue("`uv sync`" in guide.getValue("resources.python"))
        assertFalse("resources.devices" in guide || "resources.dependencies" in guide)
    }
}
