package dev.taxilane.infrastructure

import dev.taxilane.domain.model.CapacityProfile
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.nio.file.Files
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SettingsKotlinRoomMigrationTest {

    private val tempDir = createTempDirectory("settings-kotlin-room")
    private val storagePath = tempDir.resolve("settings.json")
    private val repository = JsonResourceLimitsRepository(JsonSettingsFile(storagePath))

    @AfterTest
    fun tearDown() {
        tempDir.toFile().deleteRecursively()
    }

    @Test
    fun `a custom gradle limit stored before the update gets one more daemon, once`() {
        storagePath.writeText("""{"schemaVersion": 1, "resources": {"profile": "CUSTOM", "custom": {"gradleDaemons": 4}}}""")

        assertEquals(5, repository.load().custom.gradleDaemons)
        repository.save(repository.load().copy(leaseMinutes = 30))

        val written = Json.parseToJsonElement(Files.readString(storagePath)).jsonObject
        assertEquals(JsonPrimitive(2), written["schemaVersion"])
        assertEquals(5, repository.load().custom.gradleDaemons)
        assertEquals(CapacityProfile.CUSTOM, repository.load().profile)
    }

    @Test
    fun `a file without a version is migrated like version 1`() {
        storagePath.writeText("""{"resources": {"custom": {"gradleDaemons": 2}}}""")

        assertEquals(3, repository.load().custom.gradleDaemons)
    }

    @Test
    fun `a custom limit saved after the update isn't raised`() {
        storagePath.writeText("""{"schemaVersion": 2, "resources": {"custom": {"gradleDaemons": 4}}}""")

        assertEquals(4, repository.load().custom.gradleDaemons)
    }

    @Test
    fun `no limit stays no limit and settings without resources are untouched`() {
        storagePath.writeText("""{"schemaVersion": 1, "resources": {"custom": {"gradleDaemons": null}}}""")
        assertNull(repository.load().custom.gradleDaemons)

        storagePath.writeText("""{"schemaVersion": 1, "themeMode": "DARK"}""")
        assertEquals(3, repository.load().custom.gradleDaemons)
    }

    @Test
    fun `the migration leaves alone shapes it doesn't expect`() {
        val shapes = listOf("[]", """{"resources": 1}""", """{"resources": {"custom": "x"}}""", """{"resources": {}}""")
        shapes.forEach { text ->
            val element = Json.parseToJsonElement(text)
            assertEquals(element, SettingsMigrations.roomForKotlinDaemon(element), text)
        }
    }
}
