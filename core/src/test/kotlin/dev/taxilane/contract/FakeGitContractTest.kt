package dev.taxilane.contract

import dev.taxilane.domain.FakeGitRepositories
import dev.taxilane.domain.executor.ShellCommandExecutor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class FakeGitContractTest : GitContract() {

    private val fake = FakeGitRepositories()

    override val executor: ShellCommandExecutor = fake
    override val root: String = "/contract"

    override fun repository(path: String, mainBranch: String) {
        fake.repository(path, mainBranch, remote = false)
    }

    override fun branch(repository: String, name: String) {
        fake.repositories.single { it.base == repository }.branches += name
    }

    override fun folder(path: String) = Unit

    @Test
    fun `a git command the fake doesn't model fails naming it`() {
        repository(base, "develop")
        val result = git("gc", "--auto")
        assertFalse(result.isSuccess)
        assertEquals("FakeGitRepositories does not model git gc --auto", result.stderr)
    }
}
