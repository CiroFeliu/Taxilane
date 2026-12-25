package dev.taxilane.domain

import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.CommandResult
import kotlin.time.Duration.Companion.seconds

class FakeGitRepositories : ScriptedShellCommandExecutor() {

    class Repository(val base: String, var mainBranch: String) {
        val worktrees = linkedMapOf<String, String?>()
        val branches = mutableSetOf<String>()
        val remoteBranches = mutableSetOf<String>()
        val merged = mutableSetOf<String>()
        val mergedOnlyInto = mutableMapOf<String, String>()
        val recordedBases = linkedMapOf<String, String>()
        val dirty = mutableMapOf<String, Int>()
        val unreadableStatus = mutableSetOf<String>()
        var failAdd: String? = null
        val prunable = mutableSetOf<String>()
        val locked = mutableSetOf<String>()
        val mergedBranches = mutableSetOf<String>()
        val config = mutableMapOf("core.bare" to "false")
        var failList = false
    }

    val repositories = mutableListOf<Repository>()
    val calls = mutableListOf<Pair<List<String>, String?>>()
    var lsof: String = ""
    var ps: String = ""
    var failsPs = false
    var timesOut: (List<String>, String?) -> Boolean = { _, _ -> false }

    fun repository(base: String, mainBranch: String = "develop", remote: Boolean = true): Repository =
        Repository(base, mainBranch).also {
            it.branches += mainBranch
            if (remote) it.remoteBranches += mainBranch
            repositories += it
        }

    fun Repository.worktree(path: String, branch: String?, merged: Boolean = false): Repository {
        worktrees[path] = branch
        branch?.let { branches += it }
        if (merged) this.merged += path
        if (merged && branch != null) mergedBranches += branch
        return this
    }

    fun ran(vararg args: String): Boolean = calls.any { it.first == args.toList() }

    fun ranIn(directory: String, vararg args: String): Boolean = calls.any { it.first == args.toList() && it.second == directory }

    override suspend fun respond(command: List<String>, workingDirectory: String?): CommandResult {
        calls += command to workingDirectory
        if (timesOut(command, workingDirectory)) throw CommandExecutionException.TimedOut(command, 30.seconds)
        if (command.firstOrNull() == "lsof") return ok(command, lsof)
        if (command.firstOrNull() == "ps") return if (failsPs) fail(command) else ok(command, ps)
        if (command.firstOrNull() != "git") return ok(command)
        val args = command.drop(1).filterNot { it == "--no-optional-locks" }
        val directory = workingDirectory?.trimEnd('/') ?: return fail(command)
        val repository = owner(directory) ?: return fail(command, "fatal: not a git repository")
        return when {
            "--git-common-dir" in args -> ok(command, "${repository.base}/.git\nfalse\n")
            args == listOf("rev-parse", "--show-prefix") -> ok(command, prefix(repository, directory))
            args.take(2) == listOf("worktree", "list") && repository.failList -> fail(command, "fatal: unable to read worktrees")
            args.take(2) == listOf("worktree", "list") -> ok(command, porcelain(repository))
            args.take(1) == listOf("show-ref") -> exists(command, repository, args.last())
            args.take(2) == listOf("rev-parse", "--verify") && !args.last().startsWith("refs/") -> verify(command, repository, args.last())
            args.take(2) == listOf("rev-parse", "--verify") -> exists(command, repository, args.last())
            args.take(1) == listOf("symbolic-ref") ->
                if ("origin/${repository.mainBranch}".removePrefix("origin/") in repository.remoteBranches) ok(command, "origin/${repository.mainBranch}\n") else fail(command)
            args.take(2) == listOf("worktree", "add") -> add(command, repository, args.drop(2))
            args.take(2) == listOf("worktree", "remove") -> {
                repository.worktrees.remove(args.last().trimEnd('/'))
                ok(command)
            }
            args.take(2) == listOf("worktree", "lock") -> {
                repository.locked += args.last().trimEnd('/')
                ok(command)
            }
            args.take(1) == listOf("status") && directory in repository.unreadableStatus -> fail(command, "fatal: index file corrupt")
            args.take(1) == listOf("status") -> ok(command, " M file\n".repeat(repository.dirty[directory] ?: 0))
            args.take(1) == listOf("rev-list") && args.last().endsWith("@{upstream}...HEAD") -> fail(command)
            args.take(1) == listOf("rev-list") -> ok(command, if (readsAsMerged(repository, directory, args.last())) "3\t0" else "0\t2")
            args.take(2) == listOf("config", "--get-regexp") ->
                ok(command, repository.recordedBases.entries.joinToString("") { (branch, base) -> "branch.$branch.gh-merge-base $base\n" })
            args.take(2) == listOf("config", "--get") -> config(command, repository, args[2])
            args.take(2) == listOf("config", "--bool") -> config(command, repository, args[2])
            args.size == 3 && args[0] == "config" && !args[1].startsWith("-") -> {
                setConfig(repository, args[1], args[2])
                ok(command)
            }
            args.take(2) == listOf("branch", "-d") || args.take(2) == listOf("branch", "-D") -> {
                repository.branches.remove(args.last())
                ok(command)
            }
            args.take(1) == listOf("fetch") -> ok(command)
            args.take(2) == listOf("merge-base", "--is-ancestor") ->
                if (isMergedBranch(repository, args[2])) ok(command) else CommandResult(command, 1, "", "")
            args.take(1) == listOf("merge-base") -> ok(command, "abc123\n")
            args.take(2) == listOf("log", "-1") || args.take(2) == listOf("reflog", "show") -> ok(command)
            else -> fail(command, "FakeGitRepositories does not model ${command.joinToString(" ")}")
        }
    }

    private fun isMergedBranch(repository: Repository, branch: String): Boolean = branch in repository.mergedBranches

    private fun readsAsMerged(repository: Repository, directory: String, range: String): Boolean =
        repository.mergedOnlyInto[directory]?.let { range.substringBefore("...") == it } ?: (directory in repository.merged)

    private fun prefix(repository: Repository, directory: String): String {
        val top = (listOf(repository.base) + repository.worktrees.keys).filter { directory == it || directory.startsWith("$it/") }.maxBy { it.length }
        return if (directory == top) "\n" else "${directory.removePrefix("$top/")}/\n"
    }

    private fun owner(directory: String): Repository? =
        repositories.flatMap { repository -> (listOf(repository.base) + repository.worktrees.keys).map { it to repository } }
            .filter { (path, _) -> directory == path || directory.startsWith("$path/") }
            .maxByOrNull { (path, _) -> path.length }
            ?.second

    private fun exists(command: List<String>, repository: Repository, ref: String): CommandResult = when {
        ref.startsWith("refs/heads/") && ref.removePrefix("refs/heads/") in repository.branches -> ok(command)
        ref.startsWith("refs/remotes/origin/") && ref.removePrefix("refs/remotes/origin/") in repository.remoteBranches -> ok(command)
        else -> fail(command)
    }

    private fun config(command: List<String>, repository: Repository, key: String): CommandResult {
        val value = repository.config[key] ?: baseKey.matchEntire(key)?.let { repository.recordedBases[it.groupValues[1]] }
        return if (value == null) CommandResult(command, 1, "", "") else ok(command, "$value\n")
    }

    private fun setConfig(repository: Repository, key: String, value: String) {
        val branch = baseKey.matchEntire(key)?.groupValues?.get(1)
        if (branch != null) repository.recordedBases[branch] = value else repository.config[key] = value
    }

    private fun verify(command: List<String>, repository: Repository, ref: String): CommandResult {
        val name = ref.removeSuffix("^{commit}")
        val known = name == "HEAD" || name in repository.branches || name.removePrefix("origin/") in repository.remoteBranches && name.startsWith("origin/")
        return if (known) ok(command, "abc123\n") else fail(command, "fatal: Needed a single revision")
    }

    private fun add(command: List<String>, repository: Repository, args: List<String>): CommandResult {
        val options = args.filter { it.startsWith("-") }
        val positional = args.filterNot { it.startsWith("-") }
        val branchIndex = args.indexOf("-b")
        val newBranch = if (branchIndex >= 0) args[branchIndex + 1] else null
        val path = positional.first { it != newBranch }
        val branch = if ("--detach" in options) null else newBranch ?: positional.last()
        val holder = (mapOf(repository.base to repository.mainBranch) + repository.worktrees).entries
            .firstOrNull { branch != null && it.value == branch && newBranch == null }
        val failure = repository.failAdd?.let { fail(command, it) }
            ?: holder?.let { CommandResult(command, 128, "", "fatal: '$branch' is already used by worktree at '${it.key}'") }
        if (failure != null) return failure
        if (branch != null && ("--track" in options || newBranch != null)) repository.branches += branch
        repository.worktrees[path.trimEnd('/')] = branch
        return ok(command)
    }

    private fun porcelain(repository: Repository): String = buildString {
        appendLine("worktree ${repository.base}")
        appendLine("HEAD 1111111111111111111111111111111111111111")
        appendLine("branch refs/heads/${repository.mainBranch}")
        repository.worktrees.toSortedMap().forEach { (path, branch) ->
            appendLine()
            appendLine("worktree $path")
            appendLine("HEAD 2222222222222222222222222222222222222222")
            if (branch == null) appendLine("detached") else appendLine("branch refs/heads/$branch")
            if (path in repository.locked) appendLine("locked")
            if (path in repository.prunable) appendLine("prunable gitdir file points to non-existent location")
        }
    }

    private val baseKey = Regex("branch\\.(.+)\\.gh-merge-base")

    private fun ok(command: List<String>, stdout: String = "") = CommandResult(command, 0, stdout, "")

    private fun fail(command: List<String>, stderr: String = "boom") = CommandResult(command, 1, "", stderr)
}
