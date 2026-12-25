package dev.taxilane.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HotMcpLaunchTest {

    @Test
    fun `arguments are quoted for Java argument files, escaping backslashes and quotes`() {
        assertEquals("\"/Users/dev/My Projects/app\"", quotedForArgumentFile("/Users/dev/My Projects/app"))
        assertEquals("\"say \\\"hi\\\"\"", quotedForArgumentFile("say \"hi\""))
        assertEquals("\"C:\\\\tools\\\\java\"", quotedForArgumentFile("C:\\tools\\java"))
    }

    @Test
    fun `the classpath is joined with the platform's separator`() {
        val launch = HotMcpLaunch("/bin/java", listOf("/a.jar", "/b.jar"), "Main", emptyList(), emptyList(), emptyList())

        assertEquals("\"-cp\"\n\"/a.jar;/b.jar\"\n\"Main\"\n", hotMcpArgumentFile(launch, ";"))
    }

    @Test
    fun `the launch directory is named after the module path`() {
        assertEquals("/w/build/taxilane/hot-mcp/apps-desktop", hotMcpLaunchDirectory("/w/", ":apps:desktop"))
    }

    @Test
    fun `problems say what to do`() {
        assertTrue(HotMcpLaunchProblem.ModuleRequired.message.contains("taxilane mcp hot-reload :desktopApp"))
        assertEquals("Gradle couldn't read the Hot Reload MCP server of :app: boom", HotMcpLaunchProblem.GradleFailed(":app", "boom").message)
    }

    @Test
    fun `the classpath separator follows the host`() {
        assertEquals(listOf(":", ";", ":"), listOf(HostOs.MACOS, HostOs.WINDOWS, HostOs.LINUX).map { it.pathSeparator })
    }
}
