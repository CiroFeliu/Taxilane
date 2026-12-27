# architecture-rules Specification

## Purpose
Keeps Taxilane's layering, composition roots and source style rules from eroding by checking the source code on every test run, so a change that breaks one of them fails the build instead of relying on review.

## Requirements

### Requirement: The rules run with the unit tests
The architecture rules SHALL run as part of `core`'s unit tests, read the Kotlin sources of `core`, `cli` and `desktopApp`, and fail with the path, line and rule of every violation. `core`'s tests SHALL be rerun when any of those sources changes, not only `core`'s own.

#### Scenario: Violation in another module
- **WHEN** a change adds an import of a `core` infrastructure class to a file under `desktopApp/src/main/kotlin/dev/taxilane/ui`
- **THEN** `./gradlew test` fails and the failure names that file, its line and the broken rule

#### Scenario: Gradle cache
- **WHEN** only a file of `cli` changes since the last successful test run
- **THEN** `./gradlew test` reruns `core`'s tests instead of reporting them up to date

### Requirement: The domain never depends on infrastructure
No file of `core`'s domain SHALL import a declaration from the infrastructure package.

#### Scenario: Use case importing an adapter
- **WHEN** a use case imports a class from `dev.taxilane.infrastructure`
- **THEN** the tests fail naming that import

### Requirement: Domain packages have no cycles
Inside the domain, models SHALL import no other project package, executor ports SHALL import none, the other ports SHALL import only models and executor ports, and use cases and infrastructure SHALL never import each other. The engine package SHALL import only models, ports and use cases, and no other package of `core` SHALL import it.

#### Scenario: Model importing a use case
- **WHEN** a file of the domain's model package imports a declaration from the use case package
- **THEN** the tests fail naming that import

#### Scenario: Port importing a use case
- **WHEN** a port in the domain's io package imports a declaration from the use case package
- **THEN** the tests fail naming that import

#### Scenario: Infrastructure importing a use case
- **WHEN** a file of `core`'s infrastructure imports a declaration from the use case package
- **THEN** the tests fail naming that import

#### Scenario: Infrastructure importing the engine
- **WHEN** a file of `core`'s infrastructure imports a declaration from the engine package
- **THEN** the tests fail naming that import

#### Scenario: Current sources
- **WHEN** the tests run on the sources of this change
- **THEN** no import between domain packages breaks the rule and no exception is listed for it

### Requirement: The domain doesn't touch the operating system
Domain files SHALL NOT use the JVM's file, path, process or system property APIs directly, except for the files on an exception list that names, per file, the APIs it uses.

#### Scenario: New system access
- **WHEN** a domain file that is not on the exception list uses `java.io.File`, `java.nio.file`, `kotlin.io.path`, `System.getProperty`, `ProcessBuilder` or `Runtime`
- **THEN** the tests fail naming the file, line and API

#### Scenario: Listed file uses a new API
- **WHEN** a file on the exception list starts using an API the list doesn't name for it
- **THEN** the tests fail naming the file and the API

### Requirement: Exception lists only shrink
Every exception list of the architecture rules SHALL describe the current sources exactly: an entry that no longer matches a violation SHALL fail the tests until it is removed, so fixing a violation also removes its exception.

#### Scenario: Violation fixed
- **WHEN** a change moves the last system access out of a domain file on the exception list without removing its entry
- **THEN** the tests fail asking to remove that entry

#### Scenario: Missing file
- **WHEN** a file named on an exception list no longer exists
- **THEN** the tests fail asking to remove that entry

### Requirement: Infrastructure is wired only in composition roots
In `desktopApp`, only `main.kt` and `AppContainer.kt` SHALL import `core` infrastructure, and the only `cli` declaration it SHALL import is `runTaxilane`. In `cli`, only `Main.kt` and `TaxilaneCli.kt` SHALL import `core` infrastructure.

#### Scenario: Screen creating an adapter
- **WHEN** a file of the desktop app's UI imports a `core` infrastructure class
- **THEN** the tests fail naming that import

#### Scenario: Desktop app using a CLI internal
- **WHEN** a desktop app file imports a `cli` declaration other than `runTaxilane`
- **THEN** the tests fail naming that import

#### Scenario: CLI text helper creating an adapter
- **WHEN** a `cli` file other than `Main.kt` and `TaxilaneCli.kt` imports a `core` infrastructure class
- **THEN** the tests fail naming that import

### Requirement: Sources have no comments
No Kotlin source of any source set and no Gradle script of the three modules or the root project SHALL contain a line or block comment. Text inside string and character literals, such as a URL, SHALL NOT count as a comment.

#### Scenario: Line comment
- **WHEN** a test file contains `val retries = 3 // enough for CI`
- **THEN** the tests fail naming that file and line

#### Scenario: KDoc
- **WHEN** a production file contains a `/** ... */` block before a function
- **THEN** the tests fail naming that file and line

#### Scenario: URL in a string
- **WHEN** a file contains `"https://herdr.dev"` or a raw string with `//` inside
- **THEN** no comment is reported for it

### Requirement: Sources have no invisible characters
No Kotlin source of any source set and no Gradle script SHALL contain a literal invisible character, as Taxilane defines it for the values it escapes and rejects, except the tabs and line breaks of the source itself. A test that needs one SHALL write it as an escape, so a diff shows what the code says.

#### Scenario: Bidirectional override in a test
- **WHEN** a test file contains `"product` followed by a literal U+202E and `ipa"`
- **THEN** the tests fail naming that file, line and code point

#### Scenario: Character outside the basic plane
- **WHEN** a production file contains a literal tag character such as U+E0049
- **THEN** the tests fail naming that file, line and code point

#### Scenario: Byte order mark in a Gradle script
- **WHEN** a Gradle script starts with a literal U+FEFF
- **THEN** the tests fail naming that script and line 1

#### Scenario: Blank letter
- **WHEN** a production file contains a literal U+3164
- **THEN** the tests fail naming that file, line and code point

#### Scenario: Escaped character
- **WHEN** a file contains `"product\u202Eipa"` or a non-ASCII letter such as `ñ`
- **THEN** no invisible character is reported for it

### Requirement: Commands are run as argv
No production source SHALL run a command through `Runtime.exec`, and only the production files on an exception list SHALL name a shell interpreter (`sh`, `bash`, `zsh`, `fish`, `cmd`, `powershell`, `pwsh`, with or without `.exe`) in a string literal.

#### Scenario: Shell in a use case
- **WHEN** a use case runs `listOf("bash", "-c", script)`
- **THEN** the tests fail naming that file and line

#### Scenario: Runtime.exec
- **WHEN** any production file calls `Runtime.getRuntime().exec(...)`
- **THEN** the tests fail naming that file and line

### Requirement: Production files stay small
No production Kotlin file of `core`, `cli` or `desktopApp` SHALL be longer than 400 lines, except for the files on an exception list, each capped at a length no higher than the one it had when listed, and the files in an exempt category. A listed file SHALL NOT grow past its cap, a cap SHALL NOT be raised, and a listed file at or under 400 lines SHALL be removed from the list.

#### Scenario: New large file
- **WHEN** a change adds a production file of 450 lines that is not on the list
- **THEN** the tests fail naming the file and its length

#### Scenario: Listed file grows
- **WHEN** a change adds lines to a listed file past its cap
- **THEN** the tests fail naming the file, its length and its cap

#### Scenario: Listed file shrinks
- **WHEN** a change splits a listed file until it has 400 lines or fewer
- **THEN** the tests fail asking to remove its entry

#### Scenario: Listed file shrinks but stays long
- **WHEN** a change removes lines from a listed file so that it ends up more than 10 lines under its cap and still over 400 lines
- **THEN** the tests fail naming the file, its length and its cap, and asking to lower the cap to its length

#### Scenario: Small fluctuation under the cap
- **WHEN** a listed file ends up between its cap and 10 lines under it
- **THEN** the length rule reports nothing for that file

### Requirement: Data files are exempt by category
A folder of production files that only hold data growing with each feature, such as the desktop app's translation tables, SHALL be exempt from the length limit as one category with its reason, instead of a cap per file. The category SHALL fail the tests once none of its files is over 400 lines, and a cap SHALL NOT be listed for a file it covers.

#### Scenario: Translation table grows
- **WHEN** a change adds texts to a translation table of the desktop app's `ui/i18n` folder, taking it past 400 lines
- **THEN** the length rule reports nothing for that file

#### Scenario: File in a subfolder
- **WHEN** a file in a subfolder of an exempt folder has more than 400 lines
- **THEN** the tests fail naming the file and its length

#### Scenario: Category no longer needed
- **WHEN** every file of an exempt folder has 400 lines or fewer, or the folder no longer exists
- **THEN** the tests fail asking to remove the category

#### Scenario: Cap inside a category
- **WHEN** the file length caps list a file that an exempt category covers
- **THEN** the tests fail asking to remove that cap

### Requirement: Length caps are never loosened against the base branch
On a pull request, a check SHALL compare the file length caps with those of the merge-base of the change and its base branch, and fail when a cap is raised or a file is added to the caps, naming the file and both values.

#### Scenario: Cap raised
- **WHEN** a pull request changes a file's cap from 1330 to 1340
- **THEN** the check fails naming the file, the merge-base's cap and the new one

#### Scenario: File added to the caps
- **WHEN** a pull request adds a file that has no cap in the merge-base to the file length caps
- **THEN** the check fails naming that file

#### Scenario: Cap lowered
- **WHEN** a pull request lowers a cap or removes a file from the caps
- **THEN** the check reports nothing for it

#### Scenario: Cap lowered in the base afterwards
- **WHEN** the base branch lowers a cap that the change doesn't touch, and the change hasn't merged it
- **THEN** the check reports nothing for it

#### Scenario: Conflict resolved with the old cap
- **WHEN** the change merges a base branch that lowered a cap and keeps the old, higher cap
- **THEN** the check fails naming the file, the base's cap and the one kept, whether or not the merge is committed yet

### Requirement: Exception counts are never raised against the base branch
On a pull request, the check SHALL also compare with the merge-base, and fail when a use case's listed count of defaulted parameters is raised or a use case is added to that list, and when the legacy file manager fake's cap is raised, naming the entry and both values.

#### Scenario: Legacy fake cap raised
- **WHEN** a pull request adds a test with the legacy fake and raises its cap from 99 to 100
- **THEN** the check fails naming the cap, 99 and 100

#### Scenario: Count lowered
- **WHEN** a pull request lowers a use case's count of defaulted parameters
- **THEN** the check reports nothing for it

#### Scenario: Legacy fake cap lowered in the base afterwards
- **WHEN** the base branch lowers the legacy fake's cap from 99 to 97 and the change, which still has 99, hasn't merged it
- **THEN** the check reports nothing for it

### Requirement: Ratchet results are never reused
When the ratchet check runs against a base branch, its result SHALL NOT be taken from an earlier run or from the build cache, since the merge-base depends on the repository's history and not only on the files checked.

#### Scenario: Base moved after a fetch
- **WHEN** the ratchet check passed against `origin/develop`, `develop` then lowers a cap and the branch is fetched again
- **THEN** running the check again reruns it, against the merge-base with the new `develop`

#### Scenario: Base merged into the change
- **WHEN** the ratchet check passed against `origin/develop`, `develop` then lowers a cap and the branch merges it keeping its own files as they were
- **THEN** running the check again reruns it against the new merge-base and fails

### Requirement: Worktree models name no runner or platform
The domain's worktree models (a worktree, the results of removing and cleaning up worktrees, and the files provisioned into one) SHALL NOT name a concrete runner, provider or the platform behind one (such as Herdr, Orca, Flutter, CocoaPods or emulators) in their property names or types, except for the properties on an exception list. Every runner and provider the domain declares SHALL be part of that vocabulary.

#### Scenario: New runner field
- **WHEN** a change adds a property `zellijFailure` to the worktree removal result and Zellij is a declared runner
- **THEN** the tests fail naming the model, the property and the runner it names

#### Scenario: New runner declared
- **WHEN** a change declares a new runner or provider in the domain
- **THEN** its name is checked by the rule without editing the rule's word list

#### Scenario: Listed property removed
- **WHEN** a change removes a property that is on the exception list
- **THEN** the tests fail asking to remove its entry

### Requirement: Use case constructors have no defaults
No constructor parameter of a use case (a class of the domain's use case package whose name ends in `UseCase`) SHALL have a default value, except for the use cases on an exception list, each listed with how many of its parameters have one, a number that SHALL NOT grow.

#### Scenario: New optional dependency
- **WHEN** a change adds a use case with a parameter `fileManager: FileManager? = null`
- **THEN** the tests fail naming the use case and the parameter

#### Scenario: Listed use case gains a default
- **WHEN** a change adds a defaulted parameter to a listed use case
- **THEN** the tests fail naming the use case, its count of defaulted parameters and the listed one

#### Scenario: Defaults removed
- **WHEN** a listed use case ends up with fewer defaulted parameters than listed
- **THEN** the tests fail asking to lower or remove its entry

### Requirement: Use cases throw only typed errors
In the domain's use case package, every `throw` of a newly constructed exception SHALL construct a typed domain error (a member of a sealed error hierarchy declared in `core`), and no file SHALL call `error`, `check`, `require`, `checkNotNull` or `requireNotNull`, except for the files on an exception list. Rethrowing a caught value SHALL NOT count.

#### Scenario: Generic exception
- **WHEN** a use case runs `throw IOException("could not read")`
- **THEN** the tests fail naming the file, the line and the exception

#### Scenario: Precondition helper
- **WHEN** a use case calls `require(name.isNotBlank())`
- **THEN** the tests fail naming the file, the line and the call

#### Scenario: Typed error
- **WHEN** a use case runs `throw WorktreeError.BranchInUse(branch)`
- **THEN** the rule reports nothing for it

#### Scenario: Function with the same name
- **WHEN** a use case calls its own private function named `check(folder)` or a member `check()` of another object
- **THEN** the rule reports nothing for it

### Requirement: Code text is in English
No string literal of a production source or of `core`'s test fixtures SHALL contain Spanish text, detected by Spanish-only letters and punctuation or by common Spanish words, except in the translation tables' exempt folder and in the literals on an exception list. Test sources SHALL NOT be checked, since they assert the Spanish translations.

#### Scenario: Spanish message in a fake
- **WHEN** a test fixture throws `IOException("copia fallida de $source")`
- **THEN** the tests fail naming the file, the line and the literal

#### Scenario: Translation table
- **WHEN** a file of the desktop app's `ui/i18n` folder holds Spanish texts
- **THEN** the rule reports nothing for it

#### Scenario: Test asserting a translation
- **WHEN** a test compares a text with its Spanish translation
- **THEN** the rule reports nothing for it

### Requirement: The legacy file manager fake only loses users
The number of test files that use the legacy file manager fake SHALL NOT exceed a cap, the cap SHALL be lowered when fewer files use it, and new tests SHALL use the coherent in-memory fake instead.

#### Scenario: New test with the legacy fake
- **WHEN** a change adds a test file that uses the legacy fake
- **THEN** the tests fail naming the count and the cap

#### Scenario: Test migrated
- **WHEN** a change moves a test file from the legacy fake to the in-memory one
- **THEN** the tests fail asking to lower the cap to the new count

### Requirement: Atomic moves happen only in the shared helper
No production source SHALL move files with the atomic move option except the shared atomic write helper, so every atomic write cleans up after a failure the same way. The rule SHALL have no exception list.

#### Scenario: Hand-written atomic write
- **WHEN** an infrastructure file creates a temporary file and moves it into place with the atomic move option itself
- **THEN** the tests fail naming the file and the line, and asking to use the shared helper

#### Scenario: The helper itself
- **WHEN** the shared helper's file uses the atomic move option
- **THEN** the rule reports nothing for it

#### Scenario: Option named in a string or a test
- **WHEN** the option's name appears only in a string literal, or in a test source
- **THEN** the rule reports nothing for it

### Requirement: The ratchet needs a merge-base
When a base branch is given, the ratchet check SHALL fail, naming that base and the reason, if it can't determine the merge-base reliably. It SHALL NOT pass, be skipped or fall back to the base branch's tip.

#### Scenario: Unknown base
- **WHEN** the check runs against a base branch that doesn't exist in the clone
- **THEN** it fails naming that base

#### Scenario: Unrelated histories
- **WHEN** the change and the base branch have no common commit
- **THEN** the check fails saying they have no merge-base

#### Scenario: Shallow clone
- **WHEN** the check runs against a base branch in a clone without the full history
- **THEN** it fails saying the full history is needed

#### Scenario: Several merge-bases
- **WHEN** the change and the base branch have more than one merge-base, and a cap is looser than in one of them
- **THEN** the check fails naming that cap

### Requirement: Herdr's config path is resolved in one place
No production source SHALL build the path of Herdr's `config.toml` or name the variable that overrides it, except the file that resolves it for every feature. The rule SHALL have no exception list.

#### Scenario: Path built in a use case
- **WHEN** a use case joins `herdr` and `config.toml` into a path, on one line or on neighbouring ones
- **THEN** the tests fail naming the file and the line, and asking to take the path from the shared source

#### Scenario: Override variable read elsewhere
- **WHEN** another production file names `HERDR_CONFIG_PATH`
- **THEN** the tests fail naming the file and the line

#### Scenario: Another tool's config
- **WHEN** a production file names a `config.toml` that isn't Herdr's
- **THEN** the rule reports nothing for it

### Requirement: Use cases don't discard failures
No use case source SHALL call `runSuspendCatching` as a statement whose result nobody reads, except for the files on an exception list with their exact count. The counts SHALL NOT grow against the merge-base of a change.

#### Scenario: Discarded result
- **WHEN** a use case contains `runSuspendCatching { store.save(entry) }` as a statement
- **THEN** the tests fail naming that file and line

#### Scenario: Failure handled
- **WHEN** a use case returns the result, assigns it or calls `onFailure`, `getOrElse` or another function on it
- **THEN** the rule reports nothing for it

#### Scenario: Exception fixed
- **WHEN** a change handles one of a listed file's discarded results without lowering its count
- **THEN** the tests fail asking to lower or remove its entry

### Requirement: The agent detector is constructed only in the engine
The architecture tests SHALL fail when production code outside `core`'s `engine` package constructs `DetectRunningAgentsUseCase`, naming the file and the line. The rule SHALL have no exception list.

#### Scenario: A command builds its own detector
- **WHEN** a file of the CLI constructs `DetectRunningAgentsUseCase`
- **THEN** the build fails naming that file and line

### Requirement: The command line doesn't measure time with the system clock
No production source of the `cli` module SHALL read the system clock in milliseconds, so elapsed time is measured with a clock that can't be set back. The rule SHALL have no exception list.

#### Scenario: Age measured with the system clock
- **WHEN** a production file of `cli` uses `System.currentTimeMillis`, called or as a reference
- **THEN** the tests fail naming the file and the line, and asking to use a `TimeSource`

#### Scenario: Timestamps and other modules
- **WHEN** a file of `cli` reads the current date to print it, or a file of another module reads the system clock
- **THEN** the rule reports nothing for it

### Requirement: One place decides what an invisible character is
Only one production source SHALL decide which characters are invisible; no other SHALL classify characters by their Unicode category to do it.

#### Scenario: Second definition
- **WHEN** another production file declares a pattern with the Unicode format category
- **THEN** the tests fail naming that file and line

### Requirement: Texts escape a multirepo's name and paths
In the CLI and the desktop app, no text SHALL include the name, the folder, the declaration path or the worktrees root of a multirepo without escaping its invisible characters.

#### Scenario: Name in a message
- **WHEN** a command prints a text that includes the multirepo's name as it is
- **THEN** the tests fail naming that file and line

#### Scenario: Escaped name
- **WHEN** the same text includes the name escaped
- **THEN** the tests pass

### Requirement: Files tests read are inputs of their task
Every file of the repository that a test source names and opens through a relative path SHALL be an input of the Gradle task that runs that source, so editing the file runs the test again instead of reusing a previous result. The tests SHALL fail naming the source, its line, the file and the build script that lacks it.

#### Scenario: Undeclared file
- **WHEN** a test of `desktopApp` reads `icons/icon.png` from its module's folder and the module's `test` task doesn't declare `desktopApp/icons/icon.png`
- **THEN** the tests fail naming that test, its line, the file and `desktopApp/build.gradle.kts`

#### Scenario: Path in pieces
- **WHEN** a test of `cli` opens `Path.of("..", "integrations", "herdr", "herdr-plugin.toml")` and the module's `test` task doesn't declare that file
- **THEN** the tests fail naming `integrations/herdr/herdr-plugin.toml`

#### Scenario: File named elsewhere in the build script
- **WHEN** a module's build script names the file only outside the task that runs the test, such as in the packaging settings or in another test task
- **THEN** the tests fail naming that file

#### Scenario: Files declared by pattern
- **WHEN** a test reads a Kotlin source that its task declares through a pattern such as `cli/src/**/*.kt`
- **THEN** no violation is reported for it

#### Scenario: Pattern that Gradle doesn't expand
- **WHEN** a task declares its files with a wildcard in a place where Gradle takes it as a literal name, such as `files("desktopApp/icons/*.png")`
- **THEN** the tests fail naming each file read through it

#### Scenario: Shared fixture
- **WHEN** a shared test fixture names and opens a file of the repository
- **THEN** the tests fail asking to open it in the test that needs it

#### Scenario: Sample path
- **WHEN** a test that stays in its module uses `"gradle.properties"` as the name of a temporary file and the repository's root has a file with that name
- **THEN** no violation is reported for it

#### Scenario: Only the Herdr plugin manifest changes
- **WHEN** only `integrations/herdr/herdr-plugin.toml` changes since the last successful test run
- **THEN** `./gradlew :cli:test` runs the tests again instead of reporting them up to date

### Requirement: Texts escape the commands a repository declares
In the CLI and the desktop app, no text that shows what a repository declares SHALL include its post-creation commands or its pools' commands without escaping its invisible characters.

#### Scenario: Command in a text
- **WHEN** a source of the CLI or the app puts a declared command in a text as it is
- **THEN** the tests fail naming that file and line

#### Scenario: Escaped command
- **WHEN** the same text shows the command escaped
- **THEN** the tests pass

### Requirement: Only the engine constructs runners
An agent runner (any production class implementing the domain's agent runner port) SHALL be constructed only in `core`'s engine package, with no exception list.

#### Scenario: Runner built in a composition root
- **WHEN** a file of `cli` or `desktopApp` constructs a runner
- **THEN** the tests fail naming the file, the line and the runner

### Requirement: Runners are not assembled from their pieces outside core
No production file outside `core` SHALL construct an agent launcher or a use case that opens a worktree, a group or a multirepo's agent in a runner; it opens them through a runner the engine built.

#### Scenario: Open use case built in the desktop app
- **WHEN** a file of `desktopApp` constructs the use case that opens a worktree in Orca
- **THEN** the tests fail naming the file, the line and the use case

#### Scenario: Launcher built in a composition root
- **WHEN** a file of `cli` or `desktopApp` constructs a runner's agent launcher
- **THEN** the tests fail naming the file, the line and the launcher

#### Scenario: Opening in a terminal
- **WHEN** a file of `desktopApp` constructs the use case that opens a worktree in a terminal, which is not a runner
- **THEN** the rule reports nothing for it

### Requirement: The engine is assembled without defaults
No constructor parameter of the engine, its ports, its options, the lookups of the devices shown in Orca, an agent launcher or an agent runner SHALL have a default value, except for the classes on an exception list, each listed with how many of its parameters have one. The check SHALL fail when a listed count doesn't match the code, and when the engine, its ports, its options or those lookups are no longer found.

#### Scenario: New optional port
- **WHEN** a change adds a port to the engine's ports with a default that does nothing
- **THEN** the tests fail naming the class and the parameter

#### Scenario: New launcher option
- **WHEN** a change adds a parameter with a default value to an agent launcher that isn't listed
- **THEN** the tests fail naming the launcher and the parameter

#### Scenario: Listed class gains a default
- **WHEN** a change adds a defaulted parameter to a listed class
- **THEN** the tests fail naming the class, its count of defaulted parameters and the listed one

#### Scenario: Defaults removed
- **WHEN** a listed class ends up with fewer defaulted parameters than listed
- **THEN** the tests fail asking to lower or remove its entry

#### Scenario: Checked class renamed
- **WHEN** a change renames the class that holds the engine's ports without updating the rule
- **THEN** the tests fail naming the class that is no longer found

#### Scenario: New device lookup
- **WHEN** a change adds a lookup of a device to show in Orca with a default that finds none
- **THEN** the tests fail naming the class and the lookup

### Requirement: Engine default counts are never raised against the base branch
On a pull request, the check SHALL also compare with the merge-base, and fail when a listed count of defaulted parameters of the classes the engine is assembled from is raised, or a class is added to that list, naming the entry and its values.

#### Scenario: Count raised
- **WHEN** a pull request adds a default to a listed launcher and raises its count
- **THEN** the check fails naming the launcher and both counts

#### Scenario: Class added to the list
- **WHEN** a pull request adds a runner that wasn't listed in the merge-base to the list
- **THEN** the check fails naming the runner

#### Scenario: List missing in the base
- **WHEN** the merge-base has no such list yet
- **THEN** the check reports nothing for its entries
