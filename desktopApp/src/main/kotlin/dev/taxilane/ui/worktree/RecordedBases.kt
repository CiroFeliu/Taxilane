package dev.taxilane.ui.worktree

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.taxilane.domain.model.MainBranch
import dev.taxilane.domain.usecase.baseFor

class RecordedBases(private val resolve: suspend () -> Result<Map<String, MainBranch>>) {

    private var latest by mutableStateOf<Result<Map<String, MainBranch>>>(Result.success(emptyMap()))
    private var startedReads = 0
    private var latestRead = 0

    fun baseOf(branch: String?, mainBranch: MainBranch?): Result<MainBranch?> = latest.baseFor(branch, mainBranch)

    suspend fun read(isWanted: () -> Boolean): Boolean {
        val read = ++startedReads
        val bases = resolve()
        if (!isWanted()) return false
        if (read > latestRead) {
            latestRead = read
            latest = bases
        }
        return true
    }
}
