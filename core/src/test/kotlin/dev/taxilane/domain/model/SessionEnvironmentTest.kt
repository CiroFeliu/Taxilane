package dev.taxilane.domain.model

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import java.util.concurrent.TimeUnit
import kotlin.io.path.absolutePathString
import kotlin.io.path.deleteExisting
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SessionEnvironmentTest {

    private val physical = setOf(
        "TAXILANE_ANDROID_DEVICE_SERIAL",
        "TAXILANE_IOS_DEVICE_UDID",
        "SHOGUN_ANDROID_DEVICE_SERIAL",
        "SHOGUN_IOS_DEVICE_UDID",
    )

    private val pool = CustomPool(
        "db",
        2,
        listOf(parsePoolTemplate("claim")),
        variables = listOf(CustomPoolVariable("DB_NAME", parsePoolTemplate("db_{slot}"))),
    )

    private val folder: Path = Files.createTempDirectory("session-environment")
    private val live: Path = folder.resolve("live.sh")
    private val state: Path = folder.resolve("taxilane-env.json")
    private val leases: Path = folder.resolve("device-leases.json")
    private val counter: Path = folder.resolve("count")
    private val next: Path = folder.resolve("next.sh")
    private val stamp: Path = folder.resolve("stamp")
    private val failing: Path = folder.resolve("fail")

    @AfterTest
    fun cleanUp() {
        folder.toFile().deleteRecursively()
    }

    @Test
    fun `a repository without device providers or pools has no acquisition names`() {
        assertEquals(emptySet(), SessionEnvironment.acquisitionNames(RepositoryProvisioning(), simulatorsSupported = true))
    }

    @Test
    fun `the emulator adds its serial and the physical device variables`() {
        val provisioning = RepositoryProvisioning(providers = RepositoryProviders(emulator = EmulatorProvider()))

        assertEquals(physical + ANDROID_SERIAL, SessionEnvironment.acquisitionNames(provisioning, simulatorsSupported = false))
    }

    @Test
    fun `the simulator counts only where simulators are supported`() {
        val provisioning = RepositoryProvisioning(providers = RepositoryProviders(iosSimulator = IosSimulatorProvider()))

        assertEquals(physical + IOS_SIMULATOR_UDID, SessionEnvironment.acquisitionNames(provisioning, simulatorsSupported = true))
        assertEquals(emptySet(), SessionEnvironment.acquisitionNames(provisioning, simulatorsSupported = false))
    }

    @Test
    fun `custom pools add their variables`() {
        val provisioning = RepositoryProvisioning(pools = listOf(pool))

        assertEquals(physical + "DB_NAME", SessionEnvironment.acquisitionNames(provisioning, simulatorsSupported = true))
    }

    @Test
    fun `without watched files the live file only unsets and exports the acquisition names`() {
        val content = SessionEnvironment.liveFile(
            file(),
            emptyMap(),
            setOf(IOS_SIMULATOR_UDID, ANDROID_SERIAL),
            listOf("PORT" to "20001", ANDROID_SERIAL to "emulator-5556"),
        )

        assertEquals("unset ANDROID_SERIAL IOS_SIMULATOR_UDID\nexport ANDROID_SERIAL='emulator-5556'\n", content)
    }

    @Test
    fun `sourcing the live file never runs what a value contains`() {
        live.writeText(SessionEnvironment.liveFile(file(), emptyMap(), setOf("VALUE"), listOf("VALUE" to "a`id`\$(id)'\$HOME")))

        assertEquals("a`id`\$(id)'\$HOME", sh(". '$live'; printf %s \"\$VALUE\""))
    }

    @Test
    fun `a released device is unset`() {
        live.writeText(SessionEnvironment.liveFile(file(), emptyMap(), setOf(ANDROID_SERIAL), emptyList()))

        assertEquals("unset", sh("export ANDROID_SERIAL=emulator-5554; . '$live'; printf %s \"\${ANDROID_SERIAL-unset}\""))
    }

    @Test
    fun `the stamp is a whole second before the second the refresh started in`() {
        assertEquals(1_699_999_999_000, SessionEnvironment.stampBefore(1_700_000_000_400))
    }

    @Test
    fun `the session refreshes once when it has no live file and only reads it afterwards`() {
        written(state)
        prepare("emulator-5556")

        assertEquals("emulator-5556", command())
        assertEquals("emulator-5556", command())
        assertEquals(1, refreshes())
    }

    @Test
    fun `a newer watched file triggers a refresh`() {
        written(state)
        prepare("emulator-5554")
        command()
        prepare("emulator-5556")
        Files.setLastModifiedTime(state, FileTime.fromMillis(System.currentTimeMillis()))

        assertEquals("emulator-5556", command())
        assertEquals(2, refreshes())
    }

    @Test
    fun `a watched file that disappears triggers a refresh`() {
        written(state)
        written(leases)
        prepare("emulator-5554")
        command()
        prepare(null)
        leases.deleteExisting()

        assertEquals("unset", command())
        assertEquals(2, refreshes())
    }

    @Test
    fun `a watched file that appears triggers a refresh`() {
        written(state)
        prepare(null)
        command()
        prepare("emulator-5556")
        leases.writeText("{}")

        assertEquals("emulator-5556", command())
        assertEquals(2, refreshes())
    }

    @Test
    fun `when taxilane fails the command runs with the last values`() {
        written(state)
        prepare("emulator-5554")
        command()
        Files.setLastModifiedTime(state, FileTime.fromMillis(System.currentTimeMillis()))
        failing.writeText("")

        assertEquals("emulator-5554", command())
    }

    @Test
    fun `when taxilane fails before any refresh the command runs without values`() {
        assertEquals("unset", command(taxilane = folder.resolve("missing").absolutePathString()))
        assertTrue(!live.exists())
    }

    @Test
    fun `paths with quotes are quoted`() {
        val line = SessionEnvironment.refreshLine(LiveEnvironmentFile("/a'b/live.sh", "/w'x", "taxilane"))

        assertTrue("'/a'\\''b/live.sh'" in line, line)
        assertTrue("'/w'\\''x'" in line, line)
    }

    private fun file(taxilane: String = script().absolutePathString()) = LiveEnvironmentFile(live.toString(), folder.toString(), taxilane)

    private fun prepare(serial: String?) {
        val watched = listOf(state, leases).associate { it.toString() to it.exists() }
        val variables = listOfNotNull(serial?.let { ANDROID_SERIAL to it })
        next.writeText(SessionEnvironment.liveFile(file(), watched, setOf(ANDROID_SERIAL), variables))
        stamp.writeText("")
        Files.setLastModifiedTime(stamp, FileTime.fromMillis(SessionEnvironment.stampBefore(System.currentTimeMillis())))
    }

    private fun script(): Path = folder.resolve("taxilane").also { script ->
        if (!script.exists()) {
            script.writeText(
                "#!/bin/sh\n" +
                    "[ \"\$1 \$2 \$3\" = 'hook session-env $folder' ] || exit 3\n" +
                    "[ -e '$failing' ] && exit 1\n" +
                    "echo x >> '$counter'\n" +
                    "cp '$next' '$live.tmp' && touch -r '$stamp' '$live.tmp' && mv '$live.tmp' '$live'\n",
            )
            script.toFile().setExecutable(true)
        }
    }

    private fun written(file: Path) {
        file.writeText("{}")
        Files.setLastModifiedTime(file, FileTime.fromMillis(System.currentTimeMillis() - 10_000))
    }

    private fun refreshes(): Int = if (counter.exists()) counter.readText().lines().count { it.isNotEmpty() } else 0

    private fun command(taxilane: String = script().absolutePathString()): String =
        sh(SessionEnvironment.refreshLine(file(taxilane)) + "printf %s \"\${ANDROID_SERIAL-unset}\"")

    private fun sh(script: String): String {
        val probe = folder.resolve("probe.sh")
        probe.writeText(script)
        val process = ProcessBuilder("sh", probe.absolutePathString()).start()
        val output = process.inputStream.bufferedReader().readText()
        assertTrue(process.waitFor(10, TimeUnit.SECONDS))
        return output
    }
}
