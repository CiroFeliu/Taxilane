package dev.taxilane.architecture

import java.nio.file.Path
import kotlin.io.path.isRegularFile
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertEquals

class RepositoryArchitectureTest {

    private val tree = SourceTree.repository

    private val repository = Path.of("").toAbsolutePath().parent

    @Test
    fun `core layers depend only on the layers below them`() {
        assertEquals(emptyList(), CoreLayers.violations(tree))
    }

    @Test
    fun `the domain touches the system only in the listed files`() {
        assertEquals(emptyList(), DomainSystemAccess.violations(tree, DOMAIN_SYSTEM_ACCESS_EXCEPTIONS))
    }

    @Test
    fun `infrastructure is wired only in the composition roots`() {
        assertEquals(emptyList(), CompositionRoots.violations(tree))
    }

    @Test
    fun `sources have no comments`() {
        assertEquals(emptyList(), NoComments.violations(tree))
    }

    @Test
    fun `sources have no invisible or bidirectional characters`() {
        assertEquals(emptyList(), InvisibleCharacters.violations(tree))
    }

    @Test
    fun `one file decides what an invisible character is`() {
        assertEquals(emptyList(), InvisibleCharacterDefinition.violations(tree))
    }

    @Test
    fun `texts escape the names and paths of multirepos`() {
        assertEquals(emptyList(), ShownMultirepos.violations(tree))
    }

    @Test
    fun `texts escape the commands a repository declares`() {
        assertEquals(emptyList(), ShownCommands.violations(tree))
    }

    @Test
    fun `commands are run as argv`() {
        assertEquals(emptyList(), ArgvCommands.violations(tree, ARGV_EXCEPTIONS))
    }

    @Test
    fun `production files stay under their length cap`() {
        assertEquals(emptyList(), FileLength.violations(tree, FILE_LENGTH_CAPS, FILE_LENGTH_EXEMPT_FOLDERS))
    }

    @Test
    fun `worktree models name no runner or platform`() {
        assertEquals(emptyList(), ModelVocabulary.violations(tree, MODEL_VOCABULARY_EXCEPTIONS))
    }

    @Test
    fun `runners are constructed only in the engine and assembled only in core`() {
        assertEquals(emptyList(), RunnerConstruction.violations(tree))
    }

    @Test
    fun `the agent detector is constructed only in the engine`() {
        assertEquals(emptyList(), AgentDetectorConstruction.violations(tree))
    }

    @Test
    fun `use case constructors have no defaults`() {
        assertEquals(emptyList(), UseCaseDefaults.violations(tree, USE_CASE_DEFAULT_EXCEPTIONS))
    }

    @Test
    fun `the engine is assembled without defaults`() {
        assertEquals(emptyList(), EngineDefaults.violations(tree, ENGINE_DEFAULT_EXCEPTIONS))
    }

    @Test
    fun `use cases throw only typed errors`() {
        assertEquals(emptyList(), TypedThrows.violations(tree, TYPED_THROW_EXCEPTIONS))
    }

    @Test
    fun `use cases don't discard failures`() {
        assertEquals(emptyList(), DiscardedFailures.violations(tree, DISCARDED_FAILURE_EXCEPTIONS))
    }

    @Test
    fun `code text is in English`() {
        assertEquals(emptyList(), EnglishText.violations(tree, FILE_LENGTH_EXEMPT_FOLDERS.keys, ENGLISH_TEXT_EXCEPTIONS))
    }

    @Test
    fun `the legacy file manager fake only loses users`() {
        assertEquals(emptyList(), LegacyFileManagerFake.violations(tree, LEGACY_FILE_MANAGER_FAKE_USERS))
    }

    @Test
    fun `files are moved atomically only in the shared helper`() {
        assertEquals(emptyList(), AtomicMoves.violations(tree))
    }

    @Test
    fun `Herdr's config path is resolved only in its shared source`() {
        assertEquals(emptyList(), HerdrConfigPath.violations(tree))
    }

    @Test
    fun `the desktop app takes the system as a parameter instead of branching on it`() {
        assertEquals(emptyList(), SystemBranches.violations(tree, SYSTEM_BRANCH_EXCEPTIONS))
    }

    @Test
    fun `the command line measures time with a clock that never goes back`() {
        assertEquals(emptyList(), CliClock.violations(tree))
    }

    @Test
    fun `a pull request that edits a page a test reads runs the test suite`() {
        val scope = DocumentationScope.of(repository.resolve(DocumentationScope.SCRIPT).readText())

        assertEquals(emptyList(), scope.violations(tree) { repository.resolve(it).isRegularFile() })
    }

    @Test
    fun `every repository file a test names is an input of its task`() {
        assertEquals(emptyList(), TestInputs.violations(tree) { repository.resolve(it).isRegularFile() })
    }
}
