## MODIFIED Requirements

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

## ADDED Requirements

### Requirement: Length caps are never loosened against the base branch
On a pull request, a check SHALL compare the file length caps with those of the base branch and fail when a cap is raised or a file is added to the caps, naming the file and both values.

#### Scenario: Cap raised
- **WHEN** a pull request changes a file's cap from 1330 to 1340
- **THEN** the check fails naming the file, the base's cap and the new one

#### Scenario: File added to the caps
- **WHEN** a pull request adds a file that has no cap in the base branch to the file length caps
- **THEN** the check fails naming that file

#### Scenario: Cap lowered
- **WHEN** a pull request lowers a cap or removes a file from the caps
- **THEN** the check reports nothing for it

### Requirement: Exception counts are never raised against the base branch
On a pull request, the check SHALL also fail when a use case's listed count of defaulted parameters is raised or a use case is added to that list, and when the legacy file manager fake's cap is raised, naming the entry and both values.

#### Scenario: Legacy fake cap raised
- **WHEN** a pull request adds a test with the legacy fake and raises its cap from 99 to 100
- **THEN** the check fails naming the cap, 99 and 100

#### Scenario: Count lowered
- **WHEN** a pull request lowers a use case's count of defaulted parameters
- **THEN** the check reports nothing for it

### Requirement: Ratchet results are never reused
When the ratchet check runs against a base branch, its result SHALL NOT be taken from an earlier run or from the build cache, since the base branch may have moved.

#### Scenario: Base moved after a fetch
- **WHEN** the ratchet check passed against `origin/develop`, `develop` then lowers a cap and the branch is fetched again
- **THEN** running the check again reruns it against the new base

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

### Requirement: Runners are constructed only in the engine
An agent runner (any production class implementing the domain's agent runner port) SHALL be constructed only in `core`'s engine package, except in the files on an exception list.

#### Scenario: Runner built in a composition root
- **WHEN** a file of `cli` or `desktopApp` that is not on the exception list constructs a runner
- **THEN** the tests fail naming the file, the line and the runner

#### Scenario: Wiring moved to the engine
- **WHEN** a listed file no longer constructs any runner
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
