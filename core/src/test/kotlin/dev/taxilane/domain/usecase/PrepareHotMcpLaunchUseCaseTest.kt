package dev.taxilane.domain.usecase

import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.io.HotMcpLaunchReader
import dev.taxilane.domain.model.DesktopAppProvider
import dev.taxilane.domain.model.HotMcpLaunchFailure
import dev.taxilane.domain.model.HotMcpLaunchProblem
import dev.taxilane.domain.model.PreparedHotMcpLaunch
import dev.taxilane.domain.model.RepositoryProviders
import dev.taxilane.domain.model.RepositoryProvisioning
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PrepareHotMcpLaunchUseCaseTest {

    private val worktree = "/home/dev/projects/worktrees/TASK-1"
    private val java = "/home/dev/.gradle/jdks/jdk-21/bin/java"
    private val jar = "/home/dev/.gradle/caches/hot-reload-mcp-1.3.0.jar"
    private val catalog = "$worktree/gradle/libs.versions.toml"
    private val buildLogic = "$worktree/build-logic"
    private val convention = "$buildLogic/convention/src/main/kotlin/HotReload.kt"
    private val directory = "$worktree/build/taxilane/hot-mcp/desktopApp"
    private val files = InMemoryFileManager().apply {
        writeText(java, "")
        writeText(jar, "")
        writeText(catalog, "")
        writeText(convention, "")
    }

    private val launchJson = """
        {"javaExecutable":"$java","classpath":["$jar"],"mainClass":"org.jetbrains.compose.reload.mcp.ComposeHotReloadMcp",
         "jvmArguments":["-Dcompose.reload.pidFile=$worktree/desktopApp/build/run/main/main.pid"],"buildFiles":["$catalog"],"buildLogicFolders":["$worktree/buildSrc","$buildLogic"],"extra":1}
    """.trimIndent()

    private inner class Reader(var json: String? = launchJson, var failure: Throwable? = null, override val fingerprint: String = "reader") : HotMcpLaunchReader {
        val reads = mutableListOf<Triple<String, String, String>>()

        override suspend fun read(worktreePath: String, module: String, outputFile: String) {
            reads += Triple(worktreePath, module, outputFile)
            failure?.let { throw it }
            json?.let { files.writeText(outputFile, it) }
        }
    }

    private val withProvider = FakeRepositoryProvisioningSource(
        mapOf(worktree to RepositoryProvisioning(providers = RepositoryProviders(desktopApp = DesktopAppProvider(":desktopApp")))),
    )

    private fun prepare(reader: Reader, source: FakeRepositoryProvisioningSource = withProvider) =
        PrepareHotMcpLaunchUseCase(source, reader, files, ":")

    @Test
    fun `the first run reads the launch through Gradle and writes the argument file`() = runTest {
        val reader = Reader()

        val prepared = prepare(reader)(worktree, ":desktopApp").getOrThrow()

        assertEquals(PreparedHotMcpLaunch(java, "$directory/server.argfile"), prepared)
        val (path, module, output) = reader.reads.single()
        assertEquals(worktree to ":desktopApp", path to module)
        assertTrue(output.startsWith("$directory/launch.json."), output)
        assertEquals(listOf("launch.json", "server.argfile"), files.listNames(directory))
        assertEquals(
            "\"-Dcompose.reload.pidFile=$worktree/desktopApp/build/run/main/main.pid\"\n\"-cp\"\n\"$jar\"\n" +
                "\"org.jetbrains.compose.reload.mcp.ComposeHotReloadMcp\"\n",
            files.readText("$directory/server.argfile"),
        )
    }

    @Test
    fun `a second run with nothing changed doesn't invoke Gradle`() = runTest {
        val reader = Reader()
        prepare(reader)(worktree, ":desktopApp").getOrThrow()

        val prepared = prepare(reader)(worktree, ":desktopApp").getOrThrow()

        assertEquals(java, prepared.javaExecutable)
        assertEquals(1, reader.reads.size)
    }

    @Test
    fun `the module defaults to the desktop app provider's`() = runTest {
        val reader = Reader()

        prepare(reader)(worktree, null).getOrThrow()

        assertEquals(":desktopApp", reader.reads.single().second)
    }

    @Test
    fun `without a module or a provider the launch can't be prepared`() = runTest {
        val unreadable = FakeRepositoryProvisioningSource(unreadable = setOf(worktree))

        listOf(FakeRepositoryProvisioningSource(), unreadable).forEach { source ->
            val error = prepare(Reader(), source)(worktree, null).exceptionOrNull()
            assertEquals(HotMcpLaunchProblem.ModuleRequired, assertIs<HotMcpLaunchFailure>(error).problem)
        }
    }

    @Test
    fun `a changed build file, or a missing build file or jar, read the launch again`() = runTest {
        val reader = Reader()
        prepare(reader)(worktree, ":desktopApp").getOrThrow()

        files.writeText(catalog, "bumped")
        prepare(reader)(worktree, ":desktopApp").getOrThrow()
        files.deleteFile(jar)
        prepare(reader)(worktree, ":desktopApp").getOrThrow()
        files.writeText(jar, "")
        files.deleteFile(catalog)
        prepare(reader)(worktree, ":desktopApp").getOrThrow()
        files.writeText(catalog, "")
        prepare(reader)(worktree, ":desktopApp").getOrThrow()

        assertEquals(5, reader.reads.size)
    }

    @Test
    fun `a kept launch that can't be read is read again`() = runTest {
        val reader = Reader()
        prepare(reader)(worktree, ":desktopApp").getOrThrow()
        files.writeText("$directory/launch.json", "not json")
        files.writeText("$directory/server.argfile", "")

        prepare(reader)(worktree, ":desktopApp").getOrThrow()

        assertEquals(2, reader.reads.size)
    }

    @Test
    fun `a Gradle failure is the result`() = runTest {
        val failure = HotMcpLaunchFailure(HotMcpLaunchProblem.GradleFailed(":desktopApp", ":desktopApp has no Hot Reload MCP task (hotMcpServer)"))

        assertEquals(failure, prepare(Reader(failure = failure))(worktree, ":desktopApp").exceptionOrNull())
    }

    @Test
    fun `no launch, an unreadable one or an empty one fail as unreadable`() = runTest {
        listOf(null, "not json", """{"javaExecutable":"$java"}""", """{"javaExecutable":"","classpath":[],"mainClass":"","jvmArguments":[],"buildFiles":[],"buildLogicFolders":[]}""")
            .forEach { json ->
                val error = prepare(Reader(json = json))(worktree, ":desktopApp").exceptionOrNull()
                assertIs<HotMcpLaunchProblem.Unreadable>(assertIs<HotMcpLaunchFailure>(error).problem, json)
            }
    }

    @Test
    fun `a launch with a classpath but no main class or java is unreadable`() = runTest {
        listOf(
            """{"javaExecutable":"$java","classpath":["$jar"],"mainClass":" ","jvmArguments":[],"buildFiles":[],"buildLogicFolders":[]}""",
            """{"javaExecutable":" ","classpath":["$jar"],"mainClass":"Main","jvmArguments":[],"buildFiles":[],"buildLogicFolders":[]}""",
        ).forEach { json ->
            val error = prepare(Reader(json = json))(worktree, ":desktopApp").exceptionOrNull()
            assertTrue(assertIs<HotMcpLaunchFailure>(error).message.contains("names no Java executable"))
        }
    }

    @Test
    fun `a kept launch that can't be opened is read through Gradle again`() = runTest {
        val reader = Reader()
        prepare(reader)(worktree, ":desktopApp").getOrThrow()
        files.unreadable += "$directory/launch.json"

        prepare(reader)(worktree, ":desktopApp").getOrThrow()

        assertEquals(2, reader.reads.size)
    }

    @Test
    fun `a module written without its leading colon is read as a project path`() = runTest {
        val reader = Reader()

        prepare(reader)(worktree, "desktopApp").getOrThrow()

        assertEquals(":desktopApp", reader.reads.single().second)
    }

    @Test
    fun `an argument file older than the launch, or a missing one, is written again without Gradle`() = runTest {
        val reader = Reader()
        prepare(reader)(worktree, ":desktopApp").getOrThrow()
        val current = files.readText("$directory/server.argfile")

        files.writeText("$directory/server.argfile", "\"-cp\"\n\"old.jar\"\n\"OldMain\"\n")
        prepare(reader)(worktree, ":desktopApp").getOrThrow()
        assertEquals(current, files.readText("$directory/server.argfile"))

        files.deleteFile("$directory/server.argfile")
        prepare(reader)(worktree, ":desktopApp").getOrThrow()
        assertEquals(current, files.readText("$directory/server.argfile"))
        assertEquals(1, reader.reads.size)
    }

    @Test
    fun `an argument file that matches the launch is left alone`() = runTest {
        val reader = Reader()
        prepare(reader)(worktree, ":desktopApp").getOrThrow()
        val writtenAt = files.lastModifiedMillis("$directory/server.argfile")

        prepare(reader)(worktree, ":desktopApp").getOrThrow()

        assertEquals(writtenAt, files.lastModifiedMillis("$directory/server.argfile"))
    }

    @Test
    fun `a launch produced by another init script is stale`() = runTest {
        prepare(Reader(fingerprint = "old script"))(worktree, ":desktopApp").getOrThrow()
        val reader = Reader(fingerprint = "new script")

        prepare(reader)(worktree, ":desktopApp").getOrThrow()
        prepare(reader)(worktree, ":desktopApp").getOrThrow()

        assertEquals(1, reader.reads.size)
    }

    @Test
    fun `a launch kept without a fingerprint is stale and doesn't fail`() = runTest {
        files.writeText("$directory/launch.json", launchJson)
        files.writeText("$directory/server.argfile", "\"OldMain\"\n")
        val reader = Reader()

        val prepared = prepare(reader)(worktree, ":desktopApp").getOrThrow()

        assertEquals(PreparedHotMcpLaunch(java, "$directory/server.argfile"), prepared)
        assertEquals(1, reader.reads.size)
        assertTrue(files.readText("$directory/server.argfile").orEmpty().contains(jar))
    }

    @Test
    fun `a build logic source changed, added, replaced by an older copy or deleted reads the launch again`() = runTest {
        val reader = Reader()
        val added = "$buildLogic/convention/src/main/kotlin/build/Added.kt"
        val changes = listOf<() -> Unit>(
            { files.writeText(convention, "bumped") },
            { files.writeText(added, "") },
            { files.setLastModifiedMillis(convention, 1) },
            { files.deleteFile(added) },
        )
        prepare(reader)(worktree, ":desktopApp").getOrThrow()

        changes.forEachIndexed { index, change ->
            change()
            prepare(reader)(worktree, ":desktopApp").getOrThrow()
            assertEquals(index + 2, reader.reads.size)
        }
    }

    @Test
    fun `build outputs, hidden files and links back to the build logic don't make the launch stale`() = runTest {
        val reader = Reader()
        files.writeText("$buildLogic/src/nested/build.gradle.kts", "")
        prepare(reader)(worktree, ":desktopApp").getOrThrow()

        files.writeText("$buildLogic/src/nested/build/classes/Nested.class", "")
        files.writeText("$buildLogic/convention/build/classes/HotReload.class", "")
        files.writeText("$buildLogic/node_modules/tool/index.js", "")
        files.writeText("$buildLogic/.gradle/checksums.lock", "")
        files.createSymbolicLink(buildLogic, "$buildLogic/convention/itself")
        prepare(reader)(worktree, ":desktopApp").getOrThrow()

        assertEquals(1, reader.reads.size)
    }

    @Test
    fun `build logic reached through a link is watched`() = runTest {
        val shared = "/home/dev/projects/shared"
        files.writeText("$shared/Linked.kt", "")
        files.writeText("$shared/folder/Inside.kt", "")
        files.createSymbolicLink("$shared/Linked.kt", "$buildLogic/convention/src/main/kotlin/Linked.kt")
        files.createSymbolicLink("$shared/folder", "$buildLogic/convention/src/main/kotlin/folder")
        val reader = Reader()
        prepare(reader)(worktree, ":desktopApp").getOrThrow()

        files.writeText("$shared/Linked.kt", "bumped")
        prepare(reader)(worktree, ":desktopApp").getOrThrow()
        files.writeText("$shared/folder/Inside.kt", "bumped")
        prepare(reader)(worktree, ":desktopApp").getOrThrow()

        assertEquals(3, reader.reads.size)
    }

    @Test
    fun `another session keeping its launch while Gradle runs doesn't break this one`() = runTest {
        prepare(Reader())(worktree, ":desktopApp").getOrThrow()
        val keptByAnother = files.readText("$directory/launch.json").orEmpty()
        files.writeText(catalog, "bumped")
        val reader = object : HotMcpLaunchReader {
            override val fingerprint = "reader"

            override suspend fun read(worktreePath: String, module: String, outputFile: String) {
                files.writeText(outputFile, launchJson)
                files.writeText("$directory/launch.json", keptByAnother)
            }
        }

        val prepared = PrepareHotMcpLaunchUseCase(withProvider, reader, files, ":")(worktree, ":desktopApp").getOrThrow()

        assertEquals(java, prepared.javaExecutable)
    }
}
