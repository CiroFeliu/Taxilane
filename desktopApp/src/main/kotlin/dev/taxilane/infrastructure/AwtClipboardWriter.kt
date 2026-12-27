package dev.taxilane.infrastructure

import dev.taxilane.domain.executor.ClipboardWriter
import java.awt.Toolkit
import java.awt.datatransfer.Clipboard
import java.awt.datatransfer.StringSelection

class AwtClipboardWriter(private val clipboard: () -> Clipboard = { Toolkit.getDefaultToolkit().systemClipboard }) : ClipboardWriter {

    override fun write(text: String): Result<Unit> = runCatching {
        clipboard().setContents(StringSelection(text), null)
    }
}
