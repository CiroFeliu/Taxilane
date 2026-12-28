package dev.taxilane.contract

import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.InMemoryFileManager
import dev.taxilane.domain.io.AndroidSdk
import dev.taxilane.infrastructure.LocalAndroidSdk
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText
import kotlin.test.AfterTest

class LocalAvdCopiesContractTest : AvdCopiesContract() {

    private val root: Path = createTempDirectory("avd-copies-contract").toRealPath()
    private val home: Path = root.resolve("avd").createDirectories()

    init {
        val data = home.resolve("$BASE.avd").createDirectories()
        data.resolve("config.ini").writeText("AvdId=$BASE\n")
        home.resolve("$BASE.ini").writeText("path=$data\n")
    }

    override val sdk: AndroidSdk = LocalAndroidSdk(
        FakeShellCommandExecutor(),
        InMemoryFileManager(),
        { variable -> home.toString().takeIf { variable == "ANDROID_AVD_HOME" } },
        userHome = root.toString(),
        osName = "Linux",
        logDirectory = root.resolve("logs"),
    )

    override val worktreesFolder: String = root.resolve("worktrees").createDirectories().toString().replace('\\', '/')

    override suspend fun copyWithoutRecord(base: String, repositoryPath: String, worktreePath: String): String =
        sdk.cloneAvd(base, repositoryPath, worktreePath).also { Files.delete(home.resolve("$it.avd/taxilane.ini")) }

    @AfterTest
    fun deleteFolder() {
        root.toFile().deleteRecursively()
    }
}
