package dev.taxilane.infrastructure

import dev.taxilane.BuildInfo
import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.HotMcpLaunchReader
import dev.taxilane.domain.model.HotMcpLaunchFailure
import dev.taxilane.domain.model.HotMcpLaunchProblem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

class GradleHotMcpLaunchReader(
    private val executor: ShellCommandExecutor,
    private val scriptDirectory: String,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : HotMcpLaunchReader {

    override val fingerprint: String = fingerprintOf(BuildInfo.VERSION, INIT_SCRIPT)

    override suspend fun read(worktreePath: String, module: String, outputFile: String) {
        val script = writeInitScript()
        withContext(ioDispatcher) {
            Files.createDirectories(Path.of(outputFile).parent)
            Files.deleteIfExists(Path.of(outputFile))
        }
        val result = executor.executeWithin(command(worktreePath, module, outputFile, script), CommandTimeouts.INSTALL, worktreePath)
        if (!result.isSuccess) throw HotMcpLaunchFailure(HotMcpLaunchProblem.GradleFailed(module, failureDetail(result.stderr, result.exitCode)))
    }

    private suspend fun writeInitScript(): Path = withContext(ioDispatcher) {
        val script = Path.of(scriptDirectory, INIT_SCRIPT_NAME)
        Files.createDirectories(script.parent)
        if (!Files.exists(script) || Files.readString(script) != INIT_SCRIPT) Files.writeString(script, INIT_SCRIPT)
        script
    }

    companion object {
        fun fingerprintOf(version: String, script: String): String =
            MessageDigest.getInstance("SHA-256").digest("$version\n$script".toByteArray()).joinToString("") { "%02x".format(it) }

        const val INIT_SCRIPT_NAME = "taxilane-hot-mcp.init.gradle.kts"
        private const val MODULE_PROPERTY = "taxilane.hotmcp.module"
        private const val OUTPUT_PROPERTY = "taxilane.hotmcp.output"
        private const val FOLDERS_PROPERTY = "taxilane.hotmcp.buildFolders"
        private const val LAUNCH_TASK = "taxilaneHotMcpLaunch"

        fun command(worktreePath: String, module: String, outputFile: String, initScript: Path): List<String> = listOf(
            Path.of(worktreePath, "gradlew").toString(),
            "-q",
            "--console=plain",
            "--no-configuration-cache",
            "-I",
            initScript.toString(),
            "-P$MODULE_PROPERTY=$module",
            "-P$OUTPUT_PROPERTY=$outputFile",
            "${module.trimEnd(':')}:$LAUNCH_TASK",
        )

        fun failureDetail(stderr: String, exitCode: Int): String {
            val lines = stderr.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val cause = lines.firstOrNull { it.startsWith(">") }.orEmpty().drop(1).trim()
            return cause.ifEmpty { lines.firstOrNull() ?: "exit code $exitCode" }
        }

        val INIT_SCRIPT = """
            val hotMcpRootBuild = generateSequence(gradle) { it.parent }.last()
            val hotMcpBuildFolders = (hotMcpRootBuild as ExtensionAware).extensions.extraProperties.let { shared ->
                if (!shared.has("$FOLDERS_PROPERTY")) shared.set("$FOLDERS_PROPERTY", java.util.concurrent.ConcurrentSkipListSet<String>())
                @Suppress("UNCHECKED_CAST")
                shared.get("$FOLDERS_PROPERTY") as MutableSet<String>
            }
            gradle.settingsEvaluated { hotMcpBuildFolders.add(rootDir.absolutePath) }
            val hotMcpModule: String? = gradle.startParameter.projectProperties["$MODULE_PROPERTY"]
            val hotMcpOutput: String? = gradle.startParameter.projectProperties["$OUTPUT_PROPERTY"]
            if (hotMcpModule != null && hotMcpOutput != null) {
                allprojects {
                    if (path == hotMcpModule) {
                        val serverName = Regex("hotMcpServer([A-Z][A-Za-z0-9]*)?")
                        val servers = tasks.withType<JavaExec>().matching { serverName.matches(it.name) }
                        tasks.register("$LAUNCH_TASK") {
                            doLast {
                                val candidates = servers.toList()
                                val server = candidates.singleOrNull { it.name == "hotMcpServer" } ?: candidates.singleOrNull()
                                    ?: throw GradleException(
                                        if (candidates.isEmpty()) "${'$'}hotMcpModule has no Hot Reload MCP task (hotMcpServer)"
                                        else "${'$'}hotMcpModule has several Hot Reload MCP tasks: " + candidates.joinToString { it.name },
                                    )
                                fun property(getter: String, key: String): String {
                                    val method = server.javaClass.methods.firstOrNull { it.name == getter && it.parameterCount == 0 }
                                        ?: throw GradleException("${'$'}{server.name} has no ${'$'}getter, so ${'$'}key can't be read")
                                    val value = (method.invoke(server) as org.gradle.api.provider.Provider<*>).orNull
                                        ?: throw GradleException("${'$'}{server.name}'s ${'$'}getter has no value")
                                    if (key == "compose.reload.mcp.headlessToolsEnabled" && value.toString() == "true") {
                                        throw GradleException("${'$'}{server.name} has its headless tools on, which need Gradle to prepare the app; run it through Gradle")
                                    }
                                    return "-D${'$'}key=${'$'}value"
                                }
                                fun headlessArgFile(): String {
                                    val argFileTask = tasks.firstOrNull { Regex("hotMcpHeadless[A-Za-z0-9]*Argfile").matches(it.name) }
                                        ?: throw GradleException("${'$'}hotMcpModule has no Hot Reload headless argfile task")
                                    val location = argFileTask.outputs.files.files.singleOrNull()
                                        ?: throw GradleException("${'$'}{argFileTask.name} doesn't declare a single argfile")
                                    return "-Dcompose.reload.headless.argFile=${'$'}{location.absolutePath}"
                                }
                                val jvmArguments = server.allJvmArgs + listOf(
                                    property("getPidFilePath", "compose.reload.pidFile"),
                                    property("getHeadlessToolsEnabled", "compose.reload.mcp.headlessToolsEnabled"),
                                    property("getHeadlessJavaBinary", "compose.reload.headless.javaBinary"),
                                    headlessArgFile(),
                                )
                                val root = rootProject.projectDir
                                val rootFiles = listOf("settings.gradle.kts", "settings.gradle", "gradle.properties", "gradle/wrapper/gradle-wrapper.properties")
                                    .map { root.resolve(it) }
                                val catalogs = root.resolve("gradle").listFiles { file -> file.name.endsWith(".versions.toml") }.orEmpty().toList() +
                                    root.resolve("gradle/libs.versions.toml")
                                val buildLogicFolders = (listOf(root.resolve("buildSrc")) + gradle.includedBuilds.map { it.projectDir })
                                    .map { it.absolutePath }.plus(hotMcpBuildFolders).distinct().minus(root.absolutePath)
                                val moduleFiles = rootProject.allprojects.flatMap { module ->
                                    listOf(module.buildFile, module.projectDir.resolve("build.gradle.kts"), module.projectDir.resolve("build.gradle"))
                                }
                                val buildFiles = (rootFiles + catalogs + moduleFiles).map { it.absolutePath }.distinct()
                                val launch = mapOf(
                                    "javaExecutable" to server.javaLauncher.get().executablePath.asFile.absolutePath,
                                    "classpath" to server.classpath.files.map { it.absolutePath },
                                    "mainClass" to server.mainClass.get(),
                                    "jvmArguments" to jvmArguments,
                                    "buildFiles" to buildFiles,
                                    "buildLogicFolders" to buildLogicFolders,
                                )
                                file(hotMcpOutput).writeText(groovy.json.JsonOutput.toJson(launch))
                            }
                        }
                    }
                }
            }

        """.trimIndent()
    }
}
