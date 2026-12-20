package dev.taxilane.smoke

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class, ExperimentalPathApi::class)
class SmokeTestWindowTest {

    private val root: Path = Files.createTempDirectory("smoke-window")
    private val report: Path = root.resolve("out/window.txt")
    private var quits = 0

    @AfterTest
    fun deleteFolder() = root.deleteRecursively()

    @Test
    fun `the window variable names the file`() {
        assertEquals("/tmp/window.txt", smokeTestWindowPath(mapOf(SMOKE_TEST_WINDOW_VARIABLE to "/tmp/window.txt")::get))
        assertNull(smokeTestWindowPath(mapOf(SMOKE_TEST_WINDOW_VARIABLE to " ")::get))
        assertNull(smokeTestWindowPath { null })
    }

    @Test
    fun `a drawn window writes the version and quits`() = runComposeUiTest {
        setContent { SmokeTestWindowEffect(report.toString(), "1.4.1", isShowing = { true }, quit = { quits++ }) }

        waitForIdle()

        assertEquals("1.4.1", Files.readString(report))
        assertEquals(1, quits)
    }

    @Test
    fun `a window that isn't showing writes nothing until it shows`() = runComposeUiTest {
        var showing by mutableStateOf(false)
        mainClock.autoAdvance = false
        setContent { SmokeTestWindowEffect(report.toString(), "1.4.1", isShowing = { showing }, quit = { quits++ }) }

        repeat(10) { mainClock.advanceTimeByFrame() }
        assertFalse(Files.exists(report))
        assertEquals(0, quits)

        showing = true
        repeat(10) { mainClock.advanceTimeByFrame() }
        assertEquals("1.4.1", Files.readString(report))
        assertEquals(1, quits)
    }

    @Test
    fun `without a file the window stays open`() = runComposeUiTest {
        setContent { SmokeTestWindowEffect(null, "1.4.1", isShowing = { true }, quit = { quits++ }) }

        waitForIdle()

        assertEquals(0, quits)
    }
}
