package dev.taxilane.ui.shell

import dev.taxilane.domain.io.UserPathEntries
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.usecase.CommandLineTool
import kotlinx.coroutines.CompletableDeferred

class SlowUserPath : UserPathEntries {
    private val answer = CompletableDeferred<Boolean>()

    fun answer(contained: Boolean) {
        answer.complete(contained)
    }

    fun fail(error: Throwable) {
        answer.completeExceptionally(error)
    }

    override suspend fun contains(folder: String) = answer.await()
    override suspend fun add(folder: String) = Unit
    override suspend fun remove(folder: String) = Unit

    fun tool(pathFolders: () -> List<String> = { emptyList() }) = CommandLineTool(
        os = HostOs.WINDOWS,
        appLauncher = null,
        home = "C:\\Users\\dev",
        pathFolders = pathFolders,
        userBinFolders = emptyList(),
        findTaxilane = { "C:\\tools\\taxilane.exe" },
        files = FakeLauncherFiles(),
        userPath = this,
    )
}
