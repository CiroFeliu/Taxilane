package dev.taxilane.cli.e2e

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class HotMcpEndToEndTest {

    private val sandbox = Sandbox()
    private val repository = sandbox.repository(
        "main-repo",
        mapOf(
            "README.md" to "main-repo\n",
            "settings.gradle.kts" to "include(\":desktopApp\")\n",
            "desktopApp/build.gradle.kts" to "plugins { kotlin(\"jvm\") }\n",
        ),
    )

    @AfterTest
    fun cleanUp() = sandbox.close()

    @Test
    fun `without a module or a desktop app provider it fails with nothing on standard output`() {
        val result = sandbox.taxilane(repository, "mcp", "hot-reload")

        assertNotEquals(0, result.exitCode, result.describe())
        assertEquals("", result.stdout, result.describe())
        assertTrue(result.stderr.contains("taxilane mcp hot-reload :desktopApp"), result.describe())
    }

    @Test
    fun `a project without Compose Hot Reload fails with nothing on standard output so the declaration falls back`() {
        sandbox.write(
            repository,
            "gradlew",
            "#!/bin/sh\necho 'FAILURE: Build failed with an exception.' >&2\necho '> :desktopApp has no Hot Reload MCP task (hotMcpServer)' >&2\nexit 1\n",
        ).toFile().setExecutable(true)

        val result = sandbox.taxilane(repository, "mcp", "hot-reload", ":desktopApp")

        assertNotEquals(0, result.exitCode, result.describe())
        assertEquals("", result.stdout, result.describe())
        assertTrue(Sandbox.isWindows || result.stderr.contains("couldn't read the Hot Reload MCP server of :desktopApp"), result.describe())
    }
}
