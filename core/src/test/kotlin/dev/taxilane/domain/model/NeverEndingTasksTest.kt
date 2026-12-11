package dev.taxilane.domain.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NeverEndingTasksTest {

    @Test
    fun `hot reload server and run tasks never end, with or without project path and target`() {
        listOf("hotMcpServer", ":desktopApp:hotMcpServer", "hotMcpServerJvm", ":apps:desktop:hotRunJvm", "hotRun", "hotRunDesktop")
            .forEach { assertTrue(isNeverEndingTask(it), it) }
    }

    @Test
    fun `ordinary tasks, options and look-alikes end`() {
        listOf("test", "koverVerify", "-q", "--continue", "hotRunner2", "hotMcpServerjvm", "hotReload", ":app:hotRunx", "hotRunAsync", ":desktopApp:hotRunAsync", "hotRunJvmAsync")
            .forEach { assertFalse(isNeverEndingTask(it), it) }
    }

    @Test
    fun `a request never ends when any of its tasks never ends`() {
        assertTrue(requestsNeverEndingTask(listOf("-q", ":desktopApp:hotMcpServer")))
        assertFalse(requestsNeverEndingTask(listOf("test", "koverVerify", "detekt", "--continue")))
    }
}
