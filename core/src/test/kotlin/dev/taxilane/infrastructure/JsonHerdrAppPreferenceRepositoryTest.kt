package dev.taxilane.infrastructure

import dev.taxilane.domain.io.HerdrAppPreferenceRepository
import java.nio.file.Files
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteIfExists
import kotlin.io.path.listDirectoryEntries
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class JsonHerdrAppPreferenceRepositoryTest {

    private val tempDir = createTempDirectory("herdr-app-preference-test")
    private val storagePath = tempDir.resolve("settings.json")

    @AfterTest
    fun tearDown() {
        tempDir.listDirectoryEntries().forEach { it.deleteIfExists() }
        tempDir.deleteIfExists()
    }

    @Test
    fun `merged branches aren't deleted when the file was written before the setting existed`() {
        Files.writeString(storagePath, """{ "themeMode": "DARK" }""")

        assertFalse(JsonHerdrAppPreferenceRepository(JsonSettingsFile(storagePath)).deletesMergedBranches())
    }

    @Test
    fun `turning it on is read back by another reader and keeps unknown fields`() {
        Files.writeString(storagePath, """{ "futureField": "kept" }""")

        JsonHerdrAppPreferenceRepository(JsonSettingsFile(storagePath)).saveDeletesMergedBranches(true)

        assertTrue(JsonHerdrAppPreferenceRepository(JsonSettingsFile(storagePath)).deletesMergedBranches())
        assertTrue(Files.readString(storagePath).contains("futureField"))
    }

    @Test
    fun `without settings merged branches are never deleted`() {
        HerdrAppPreferenceRepository.NONE.saveDeletesMergedBranches(true)

        assertFalse(HerdrAppPreferenceRepository.NONE.deletesMergedBranches())
    }
}
