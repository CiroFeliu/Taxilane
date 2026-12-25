package dev.taxilane.ui.shell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class NoticeDismissal(stored: () -> Boolean, private val remember: (Boolean) -> Unit) {
    var dismissed by mutableStateOf(stored())
        private set

    fun dismiss() = change(true)

    fun forget() {
        if (dismissed) change(false)
    }

    private fun change(value: Boolean) {
        dismissed = value
        remember(value)
    }
}
