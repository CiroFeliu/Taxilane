package dev.taxilane.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.graphics.toComposeImageBitmap
import javax.imageio.ImageIO
import java.awt.datatransfer.StringSelection

private object AppIcon {
    fun load(): Painter =
        BitmapPainter(ImageIO.read(javaClass.getResource("/icons/icon.png")).toComposeImageBitmap())
}

@Composable
fun rememberAppIconPainter(): Painter = remember { AppIcon.load() }

@OptIn(ExperimentalComposeUiApi::class)
suspend fun Clipboard.copyText(text: String) {
    setClipEntry(ClipEntry(StringSelection(text)))
}
