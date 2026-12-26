package dev.taxilane.domain.usecase

import dev.taxilane.domain.model.ProcessIdentity
import dev.taxilane.domain.FakeProvisioningRecordStore
import dev.taxilane.domain.FakeProcessLiveness
import dev.taxilane.domain.FakeFileManager
import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.FakeShellCommandExecutor
import dev.taxilane.domain.executor.CommandResult
import dev.taxilane.domain.model.PodsInstallNeeded
import dev.taxilane.domain.model.PodsInstallReason
import dev.taxilane.domain.model.PodsPreparation
import dev.taxilane.domain.model.RepositoryProviders
import dev.taxilane.domain.model.RepositoryProvisioning
import dev.taxilane.domain.model.XcodeProvider
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PrepareCocoaPodsUseCaseTest {
    private val liveness = FakeProcessLiveness()
    private val records = FakeProvisioningRecordStore(liveness = liveness)
    private val base = "/home/dev/projects/main-repo"
    private val worktree = "/home/dev/projects/main-repo-worktrees/task-123"
    private val lock = "PODFILE CHECKSUM: abc"

    private val cloneCommand = listOf("cp", "-c", "-R", "$base/iosApp/Pods", "$worktree/iosApp/Pods")

    private fun executor(
        tracked: String = "iosApp/Podfile.lock\u0000",
        listing: (List<String>) -> CommandResult = { FakeShellCommandExecutor.success(it, tracked) },
        clone: (List<String>) -> CommandResult = { FakeShellCommandExecutor.success(it) },
    ) = FakeShellCommandExecutor { command -> if (command.first() == "git") listing(command) else clone(command) }

    private fun fileManager(existing: List<String> = listOf("$base/iosApp/Pods/Manifest.lock"), baseManifest: String? = lock) =
        FakeFileManager(existing = existing).apply {
            contents["$worktree/iosApp/Podfile.lock"] = lock
            baseManifest?.let { contents["$base/iosApp/Pods/Manifest.lock"] = it }
        }

    private fun source(xcode: XcodeProvider? = XcodeProvider(cocoaPods = true)) = FakeRepositoryProvisioningSource(
        byRepository = mapOf(base to RepositoryProvisioning(providers = RepositoryProviders(xcode = xcode))),
    )

    private suspend fun prepare(
        executor: FakeShellCommandExecutor = executor(),
        fileManager: FakeFileManager = fileManager(),
        source: FakeRepositoryProvisioningSource = source(),
        isMacOs: Boolean = true,
    ) = PrepareCocoaPodsUseCase(executor, fileManager, source, isMacOs, DependencyFolders(fileManager, records)).prepare(base, worktree)

    @Test
    fun `does nothing when the option is off`() = runTest {
        val executor = executor()

        assertEquals(PodsPreparation(), prepare(executor = executor, source = source(XcodeProvider())))
        assertTrue(executor.executedCommands.isEmpty())
    }

    @Test
    fun `does nothing off macOS`() = runTest {
        val executor = executor()

        assertEquals(PodsPreparation(), prepare(executor = executor, isMacOs = false))
        assertTrue(executor.executedCommands.isEmpty())
    }

    @Test
    fun `clones the base pods of a lock in a subfolder when the manifest matches`() = runTest {
        val executor = executor()

        val result = prepare(executor = executor)

        assertEquals(PodsPreparation(cloned = listOf("iosApp")), result)
        assertTrue(executor.executedCommands.contains(cloneCommand))
        assertEquals(listOf("git", "ls-files", "-z", "--", ":(glob)**/Podfile.lock"), executor.executedCommands.first())
        assertEquals(worktree, executor.workingDirectories.first())
    }

    @Test
    fun `clones the pods of a lock at the root`() = runTest {
        val fileManager = FakeFileManager(existing = listOf("$base/Pods/Manifest.lock")).apply {
            contents["$worktree/Podfile.lock"] = lock
            contents["$base/Pods/Manifest.lock"] = lock
        }
        val executor = executor(tracked = "Podfile.lock\u0000")

        assertEquals(PodsPreparation(cloned = listOf(".")), prepare(executor = executor, fileManager = fileManager))
        assertTrue(executor.executedCommands.contains(listOf("cp", "-c", "-R", "$base/Pods", "$worktree/Pods")))
    }

    @Test
    fun `finds nothing without a tracked lock`() = runTest {
        val executor = executor(tracked = "")

        assertEquals(PodsPreparation(), prepare(executor = executor))
        assertEquals(1, executor.executedCommands.size)
    }

    @Test
    fun `leaves existing pods alone`() = runTest {
        val executor = executor()
        val fileManager = fileManager(existing = listOf("$base/iosApp/Pods/Manifest.lock", "$worktree/iosApp/Pods"))

        assertEquals(PodsPreparation(), prepare(executor = executor, fileManager = fileManager))
        assertTrue(cloneCommand !in executor.executedCommands)
    }

    @Test
    fun `reports pod install when the base has no pods`() = runTest {
        val result = prepare(fileManager = fileManager(existing = emptyList(), baseManifest = null))

        assertEquals(listOf(PodsInstallNeeded("iosApp", PodsInstallReason.BASE_HAS_NO_PODS)), result.installNeeded)
    }

    @Test
    fun `reports pod install when the base pods differ`() = runTest {
        val executor = executor()

        val result = prepare(executor = executor, fileManager = fileManager(baseManifest = "PODFILE CHECKSUM: old"))

        assertEquals(listOf(PodsInstallNeeded("iosApp", PodsInstallReason.BASE_PODS_DIFFER)), result.installNeeded)
        assertTrue(cloneCommand !in executor.executedCommands)
    }

    @Test
    fun `removes a partial clone and reports pod install when the clone fails`() = runTest {
        val fileManager = fileManager()

        val result = prepare(executor = executor(clone = { FakeShellCommandExecutor.failure(it) }), fileManager = fileManager)

        assertEquals(listOf(PodsInstallNeeded("iosApp", PodsInstallReason.CLONE_FAILED)), result.installNeeded)
        assertEquals(listOf("$worktree/iosApp/Pods"), fileManager.deletedRecursively)
    }

    @Test
    fun `reports an error instead of throwing when the locks can't be listed`() = runTest {
        val result = prepare(executor = executor(listing = { FakeShellCommandExecutor.failure(it, stderr = "not a git repository") }))

        assertEquals("not a git repository", assertNotNull(result.error))
        assertTrue(result.cloned.isEmpty())
    }
    @Test
    fun `does nothing without the xcode provider`() = runTest {
        assertEquals(PodsPreparation(), prepare(source = source(null)))
    }

    @Test
    fun `a failing listing reports git's message, a generic one or the error's name`() = runTest {
        val silent = executor(listing = { FakeShellCommandExecutor.failure(it, stderr = " ") })
        val throwing = executor(listing = { throw IllegalStateException() })

        assertEquals(PodsPreparation(error = "git ls-files failed"), prepare(executor = silent))
        assertEquals(PodsPreparation(error = "IllegalStateException"), prepare(executor = throwing))
    }

    @Test
    fun `pods whose clone was killed midway are cloned again`() = runTest {
        val fileManager = fileManager(existing = listOf("$base/iosApp/Pods/Manifest.lock", "$worktree/iosApp/Pods"))
        records.startFolder(worktree, "iosApp/Pods")
        liveness.dead += liveness.currentProcess
        liveness.currentProcess = ProcessIdentity(2000, 2)

        assertEquals(PodsPreparation(cloned = listOf("iosApp")), prepare(fileManager = fileManager))
        assertEquals(listOf("$worktree/iosApp/Pods"), fileManager.deletedRecursively)
    }

    @Test
    fun `interrupted pods are kept when the base has none to clone`() = runTest {
        val fileManager = fileManager(existing = listOf("$worktree/iosApp/Pods"), baseManifest = null)
        records.startFolder(worktree, "iosApp/Pods")
        records.endFolder(worktree, "iosApp/Pods", complete = false)

        val result = prepare(fileManager = fileManager)

        assertEquals(PodsPreparation(installNeeded = listOf(PodsInstallNeeded("iosApp", PodsInstallReason.BASE_HAS_NO_PODS))), result)
        assertTrue(fileManager.deletedRecursively.isEmpty())
    }

    @Test
    fun `a failed first install doesn't count as present`() = runTest {
        val pods = "$worktree/iosApp/Pods"
        val fileManager = fileManager().apply { lockedFolders = setOf(pods) }
        val failing = executor(clone = { command ->
            fileManager.writeText(pods, "")
            FakeShellCommandExecutor.failure(command)
        })

        assertEquals(listOf(PodsInstallNeeded("iosApp", PodsInstallReason.CLONE_FAILED)), prepare(failing, fileManager).installNeeded)
        fileManager.lockedFolders = emptySet()

        assertEquals(PodsPreparation(cloned = listOf("iosApp")), prepare(fileManager = fileManager))
    }

    @Test
    fun `pods installed by hand after a failed clone are left alone`() = runTest {
        val fileManager = fileManager()
        val failing = executor(clone = { command ->
            fileManager.writeText("$worktree/iosApp/Pods", "")
            FakeShellCommandExecutor.failure(command)
        })
        prepare(failing, fileManager)
        fileManager.deletedRecursively.clear()
        fileManager.writeText("$worktree/iosApp/Pods", "")

        assertEquals(PodsPreparation(), prepare(fileManager = fileManager))
        assertTrue(fileManager.deletedRecursively.isEmpty())
    }
}
