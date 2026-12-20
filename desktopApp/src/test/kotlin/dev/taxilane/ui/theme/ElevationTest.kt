package dev.taxilane.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class ElevationTest {

    @Test
    fun `only raised surfaces have a border stroke`() {
        listOf(LightElevation, DarkElevation).forEach { elevation ->
            assertNull(elevation.level0.stroke)
            assertEquals(BorderStroke(ElevationBorderWidth, checkNotNull(elevation.level2.border)), elevation.level2.stroke)
        }
    }

    @Test
    fun `a surface draws its container, and its border when it has one`() = runComposeUiTest {
        val flat = ElevationLevel(container = Color.Red, border = null, shadow = 0.dp)
        val raised = ElevationLevel(container = Color.Red, border = Color.Blue, shadow = 4.dp)
        setContent {
            Column {
                Box(Modifier.testTag("flat").size(20.dp).elevation(flat, RoundedCornerShape(0.dp)))
                Box(Modifier.padding(8.dp).testTag("raised").size(20.dp).elevation(raised, RoundedCornerShape(0.dp)))
            }
        }

        val flatPixels = onNodeWithTag("flat").captureToImage().toPixelMap()
        val raisedPixels = onNodeWithTag("raised").captureToImage().toPixelMap()
        assertEquals(Color.Red, flatPixels[0, 10])
        assertEquals(Color.Blue, raisedPixels[0, 10])
        assertEquals(Color.Red, raisedPixels[10, 10])
    }
}
