package dev.taxilane.domain.io

import dev.taxilane.domain.model.AgentLaunchLine
import dev.taxilane.domain.model.HerdrAppError
import dev.taxilane.domain.model.HerdrAppLaunch
import dev.taxilane.domain.model.HerdrAppSpace
import dev.taxilane.domain.model.HerdrAppTerminal

interface HerdrAppClient {

    fun isInstalled(): Boolean

    fun location(): String? = null

    suspend fun coreRunning(): Boolean

    suspend fun windowRunning(): Boolean

    suspend fun startWindow()

    suspend fun terminals(): List<HerdrAppTerminal>

    suspend fun spaces(): List<HerdrAppSpace>

    suspend fun newSpace(name: String, folder: String, shell: List<String>, line: AgentLaunchLine, focus: Boolean): HerdrAppLaunch

    suspend fun newTab(space: String, folder: String, shell: List<String>, line: AgentLaunchLine, focus: Boolean): HerdrAppLaunch

    suspend fun focusAgent(terminal: String)

    suspend fun closeSpace(space: String)

    suspend fun killTerminal(terminal: String)

    companion object {
        val NONE: HerdrAppClient = object : HerdrAppClient {
            override fun isInstalled(): Boolean = false
            override suspend fun coreRunning(): Boolean = false
            override suspend fun windowRunning(): Boolean = false
            override suspend fun startWindow(): Unit = throw HerdrAppError.NotInstalled
            override suspend fun terminals(): List<HerdrAppTerminal> = emptyList()
            override suspend fun spaces(): List<HerdrAppSpace> = emptyList()
            override suspend fun newSpace(name: String, folder: String, shell: List<String>, line: AgentLaunchLine, focus: Boolean): HerdrAppLaunch = throw HerdrAppError.NotInstalled
            override suspend fun newTab(space: String, folder: String, shell: List<String>, line: AgentLaunchLine, focus: Boolean): HerdrAppLaunch = throw HerdrAppError.NotInstalled
            override suspend fun focusAgent(terminal: String): Unit = throw HerdrAppError.NotInstalled
            override suspend fun closeSpace(space: String): Unit = throw HerdrAppError.NotInstalled
            override suspend fun killTerminal(terminal: String): Unit = throw HerdrAppError.NotInstalled
        }
    }
}
