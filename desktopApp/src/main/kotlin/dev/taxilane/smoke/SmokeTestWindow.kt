package dev.taxilane.smoke

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos

const val SMOKE_TEST_WINDOW_VARIABLE = "TAXILANE_SMOKE_TEST_WINDOW"

private const val FRAMES_TO_DRAW = 3

fun smokeTestWindowPath(variable: (String) -> String?): String? =
    variable(SMOKE_TEST_WINDOW_VARIABLE)?.takeIf(String::isNotBlank)

@Composable
fun SmokeTestWindowEffect(reportPath: String?, version: String, isShowing: () -> Boolean, quit: () -> Unit) {
    LaunchedEffect(reportPath) {
        if (reportPath == null) return@LaunchedEffect
        while (!isShowing()) withFrameNanos { }
        repeat(FRAMES_TO_DRAW) { withFrameNanos { } }
        writeSmokeTestFile(reportPath, version)
        quit()
    }
}
