package dev.taxilane.domain.usecase

import dev.taxilane.domain.executor.CommandExecutionException
import dev.taxilane.domain.executor.CommandTimeouts
import dev.taxilane.domain.executor.ShellCommandExecutor
import dev.taxilane.domain.io.FileManager
import dev.taxilane.domain.io.MultirepoSource
import dev.taxilane.domain.model.KnownMultirepos
import dev.taxilane.domain.model.Multirepo
import dev.taxilane.domain.model.MultirepoUnavailability
import dev.taxilane.domain.model.UnavailableMultirepo
import dev.taxilane.domain.model.InvalidSharedEnvironment
import dev.taxilane.domain.model.MultirepoDeclaration
import dev.taxilane.domain.model.MultirepoRepository
import dev.taxilane.domain.model.joinPath
import dev.taxilane.domain.model.WorktreeError
import dev.taxilane.domain.model.MAX_MULTIREPO_NAME_LENGTH
import dev.taxilane.domain.model.hasInvisibleCharacters
import dev.taxilane.domain.model.isValidMultirepoAlias
import dev.taxilane.domain.model.isValidMultirepoName
import dev.taxilane.domain.model.isValidMultirepoPath
import dev.taxilane.domain.model.normalizePath
import dev.taxilane.domain.model.sameDirectory
import dev.taxilane.domain.model.runSuspendCatching
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import java.nio.file.Path

data class MultirepoContext(
    val multirepo: Multirepo,
    val directory: String,
    val repositoryPath: String?,
) {
    val alias: String?
        get() = repositoryPath?.let { path -> multirepo.repositories.firstOrNull { sameDirectory(it.path, path) }?.alias }

    val atFolder: Boolean
        get() = repositoryPath == null ||
            (sameDirectory(repositoryPath, multirepo.folder) && isInside(normalizePath(directory), normalizePath(multirepo.folder)))
}

class ResolveMultirepoUseCase(
    private val source: MultirepoSource,
    private val executor: ShellCommandExecutor,
    private val fileManager: FileManager,
    private val isValidPath: (String) -> Boolean = ::isValidMultirepoPath,
) {
    suspend operator fun invoke(directory: String): Result<MultirepoContext?> = runSuspendCatching {
        locate(directory).getOrThrow()?.also { validate(it.multirepo) }
    }

    suspend fun locate(directory: String): Result<MultirepoContext?> = runSuspendCatching {
        val known = source.knownFolders().map(::normalizePath)
        if (known.isEmpty()) return@runSuspendCatching null
        val above = approvedAbove(directory, known)
        val repository = ResolveRepositoryUseCase(executor)(directory).getOrElse { if (it is WorktreeError) null else throw it }
        val multirepo = above ?: repository?.let(::declaring) ?: return@runSuspendCatching null
        MultirepoContext(multirepo, directory, repository)
    }

    suspend fun at(folder: String): Result<Multirepo> = runSuspendCatching {
        val declaration = source.read(folder) ?: throw WorktreeError.MultirepoNotFound(folder)
        build(normalizePath(folder), declaration).also { validate(it) }
    }

    fun nearestDeclaration(directory: String): Multirepo? {
        var current: Path? = Path.of(directory).normalize()
        while (current != null) {
            val folder = normalizePath(current.toString()).ifEmpty { "/" }
            source.read(folder)?.let { return build(folder, it) }
            current = current.parent
        }
        return null
    }

    private fun parsedListing(): KnownMultirepos {
        val available = mutableListOf<Multirepo>()
        val unavailable = mutableListOf<UnavailableMultirepo>()
        source.knownFolders().forEach { folder ->
            val normalized = normalizePath(folder)
            val declaration = runSuspendCatching { source.read(folder) }.getOrElse { error ->
                unavailable += UnavailableMultirepo(normalized, unavailabilityOf(error))
                return@forEach
            }
            when {
                declaration != null -> available += build(normalized, declaration)
                fileManager.exists(folder) -> unavailable += UnavailableMultirepo(normalized, MultirepoUnavailability.DeclarationMissing)
                else -> unavailable += UnavailableMultirepo(normalized, MultirepoUnavailability.FolderUnreachable)
            }
        }
        return KnownMultirepos(available, unavailable)
    }

    suspend fun listing(): KnownMultirepos = coroutineScope {
        val parsed = parsedListing()
        val rejections = parsed.available.map { multirepo -> async { rejectionOf(multirepo) } }.awaitAll()
        KnownMultirepos(
            available = parsed.available.zip(rejections).filter { (_, rejection) -> rejection == null }.map { (multirepo, _) -> multirepo },
            unavailable = parsed.unavailable + rejections.filterNotNull(),
        )
    }

    private suspend fun rejectionOf(multirepo: Multirepo): UnavailableMultirepo? {
        val outcome = withTimeoutOrNull(CommandTimeouts.LISTING) { runSuspendCatching { validateDeclaration(multirepo) } }
            ?: Result.failure(CommandExecutionException.TimedOut(listOf("git", "rev-parse"), CommandTimeouts.LISTING))
        return outcome.exceptionOrNull()?.let { UnavailableMultirepo(multirepo.folder, unavailabilityOf(it)) }
    }

    fun known(): List<Multirepo> = parsedListing().available

    fun unavailableAt(folder: String): UnavailableMultirepo? =
        parsedListing().unavailable.firstOrNull { sameDirectory(it.folder, folder) }

    private fun unavailabilityOf(error: Throwable): MultirepoUnavailability = when (error) {
        is WorktreeError.InvalidMultirepo -> MultirepoUnavailability.InvalidDeclaration(error.detail)
        is WorktreeError.LocalFileUnreadable -> MultirepoUnavailability.ReadFailed(error.reason.orEmpty())
        else -> MultirepoUnavailability.ReadFailed(error.message.orEmpty())
    }

    fun approved(): List<Multirepo> = known().filter { it.approved }

    fun declaring(repository: String): Multirepo? =
        approved().firstOrNull { multirepo -> multirepo.repositories.any { sameDirectory(it.path, repository) } }

    fun build(folder: String, declaration: MultirepoDeclaration): Multirepo {
        val multirepo = Multirepo(folder, declaration, fileManager.exists(joinPath(folder, ".git")), localAgent = source.agent(folder))
        val registered = source.knownFolders().any { sameDirectory(it, folder) }
        return multirepo.copy(approved = registered && source.isApproved(folder, multirepo.approvalSubject))
    }

    private fun approvedAbove(directory: String, known: List<String>): Multirepo? {
        var current: Path? = Path.of(directory).normalize()
        while (current != null) {
            val folder = normalizePath(current.toString()).ifEmpty { "/" }
            if (known.any { sameDirectory(it, folder) }) {
                val declaration = source.read(folder)
                if (declaration != null) {
                    val multirepo = build(folder, declaration)
                    if (multirepo.approved) return multirepo
                }
            }
            current = current.parent
        }
        return null
    }

    suspend fun validate(multirepo: Multirepo) {
        validateDeclaration(multirepo)
        missingRepositories(multirepo).firstOrNull()?.let { repository ->
            throw WorktreeError.InvalidMultirepo(multirepo.declarationPath, "repository '${repository.alias}' at ${repository.path} isn't a Git repository")
        }
    }

    private suspend fun missingRepositories(multirepo: Multirepo): List<MultirepoRepository> = multirepo.repositories.filter { isMissing(it) }

    suspend fun isMissing(repository: MultirepoRepository): Boolean {
        val resolved = if (fileManager.exists(repository.path)) repositoryAt(repository.path) else null
        return resolved == null || !sameDirectory(resolved, repository.path)
    }

    private suspend fun repositoryAt(directory: String): String? = ResolveRepositoryUseCase(executor)(directory).getOrElse { error ->
        if (meansNoRepository(directory, error)) null else throw error
    }

    private fun meansNoRepository(directory: String, error: Throwable): Boolean = when (error) {
        is WorktreeError.RepositoryNotFound, is WorktreeError.BareRepositoryNotSupported -> true
        is CommandExecutionException.TimedOut -> false
        is CommandExecutionException -> !fileManager.isDirectory(directory)
        else -> false
    }

    suspend fun validateDeclaration(multirepo: Multirepo) {
        fun invalid(detail: String): Nothing = throw WorktreeError.InvalidMultirepo(multirepo.declarationPath, detail)
        val declaration = multirepo.declaration
        if (declaration.worktreesRoot.isBlank()) invalid("worktreesRoot is missing")
        if (hasInvisibleCharacters(declaration.worktreesRoot)) invalid("worktreesRoot contains control or invisible characters")
        if ((declaration.repos.keys + declaration.defaultRepos).any(::hasInvisibleCharacters)) invalid("an alias contains control or invisible characters")
        val workspaceAlias = declaration.workspace?.alias
        if (workspaceAlias != null && hasInvisibleCharacters(workspaceAlias)) invalid("the workspace alias contains control or invisible characters")
        declaration.repos.entries.firstOrNull { hasInvisibleCharacters(it.value) }?.let {
            invalid("the path of '${it.key}' contains control or invisible characters")
        }
        val name = multirepo.declaredName
        if (name != null && !isValidMultirepoName(name)) {
            invalid("the name must have at most $MAX_MULTIREPO_NAME_LENGTH characters and no control or invisible characters")
        }
        declaration.repos.keys.firstOrNull { !isValidMultirepoAlias(it) }?.let {
            invalid("alias '$it' must use only lowercase letters, digits and hyphens")
        }
        if (!isValidPath(declaration.worktreesRoot)) invalid("worktreesRoot isn't a valid path")
        declaration.repos.entries.firstOrNull { !isValidPath(it.value) }?.let {
            invalid("the path of '${it.key}' isn't a valid path")
        }
        declaration.defaultRepos.firstOrNull { it !in declaration.repos }?.let {
            invalid("'$it' isn't a declared repository")
        }
        try {
            multirepo.sharedVariables()
        } catch (error: InvalidSharedEnvironment) {
            invalid(error.message)
        }
        declaration.workspace?.takeIf { it.enabled }?.let { workspace ->
            if (!isValidMultirepoAlias(workspace.alias)) {
                invalid("workspace alias '${workspace.alias}' must use only lowercase letters, digits and hyphens")
            }
            if (workspace.alias in declaration.repos && multirepo.declaredRepositories.none { it.alias == workspace.alias && sameDirectory(it.path, multirepo.folder) }) {
                invalid("workspace alias '${workspace.alias}' is already a repository")
            }
        }
        val enclosing = repositoryAt(multirepo.folder)
        if (enclosing != null && !sameDirectory(enclosing, multirepo.folder)) {
            invalid("a multirepo can't be declared inside the repository $enclosing")
        }
    }
}
