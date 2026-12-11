package dev.taxilane.domain.io

import dev.taxilane.domain.model.HotMcpLaunchFailure
import dev.taxilane.domain.model.HotMcpLaunchProblem

interface HotMcpLaunchReader {
    suspend fun read(worktreePath: String, module: String, outputFile: String)

    companion object {
        val NONE: HotMcpLaunchReader = object : HotMcpLaunchReader {
            override suspend fun read(worktreePath: String, module: String, outputFile: String) =
                throw HotMcpLaunchFailure(HotMcpLaunchProblem.GradleFailed(module, "reading launches isn't available here"))
        }
    }
}
