package dev.taxilane.ui

import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeFalse
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.io.File
import java.nio.file.Files
import javax.swing.JFileChooser
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class FilePickerTest {

    private val folder: File = Files.createTempDirectory("picker").toFile().canonicalFile

    @AfterTest
    fun tearDown() {
        folder.delete()
    }

    @Test
    fun `the Java chooser picks folders, hidden ones included, from the current one`() = runBlocking {
        lateinit var shown: JFileChooser
        val picker = SwingFolderPicker { chooser ->
            shown = chooser
            chooser.selectedFile = folder
            JFileChooser.APPROVE_OPTION
        }

        assertEquals(folder.absolutePath, picker.pickDirectory(folder.absolutePath, "Select a folder"))
        assertEquals("Select a folder", shown.dialogTitle)
        assertEquals(JFileChooser.DIRECTORIES_ONLY, shown.fileSelectionMode)
        assertEquals(false, shown.isFileHidingEnabled)
    }

    @Test
    fun `cancelling the Java chooser returns nothing`() = runBlocking {
        val picker = SwingFolderPicker { JFileChooser.CANCEL_OPTION }

        assertNull(picker.pickDirectory("", "Select a folder"))
    }

    @Test
    fun `the native dialog starts at the folder and returns the picked one`() = runBlocking {
        var start: PlatformFile? = null
        lateinit var settings: FileKitDialogSettings

        val picked = pickWithFileKit(folder, "Select a folder", owner = null) { directory, shownSettings ->
            start = directory
            settings = shownSettings
            directory
        }

        assertEquals(folder.absolutePath, picked)
        assertEquals(PlatformFile(folder), start)
        assertEquals("Select a folder", settings.title)
        assertNull(settings.parent)
    }

    @Test
    fun `the native dialog without a folder starts anywhere and can be cancelled`() = runBlocking {
        assertNull(pickWithFileKit(null, "Select a folder", owner = null) { directory, _ -> directory })
    }

    @Test
    fun `the native dialog belongs to the window that opened it`() {
        assumeFalse(GraphicsEnvironment.isHeadless())
        val owner = Frame()
        lateinit var settings: FileKitDialogSettings

        runBlocking {
            pickWithFileKit(null, "Select a folder", owner) { _, shownSettings ->
                settings = shownSettings
                null
            }
        }

        assertNotNull(settings.parent)
        owner.dispose()
    }

    @Test
    fun `a path is relative only when it is inside the base repository`() {
        assertEquals("gradle/local", relativeIfInsideBase("/home/dev/projects/main-repo", "/home/dev/projects/main-repo/gradle/local"))
        assertNull(relativeIfInsideBase("/home/dev/projects/main-repo", "/home/dev/projects/main-repo"))
        assertNull(relativeIfInsideBase("/home/dev/projects/main-repo", "/home/dev/projects/api"))
        assertNull(relativeIfInsideBase(" ", "/home/dev/projects/api"))
    }
}
