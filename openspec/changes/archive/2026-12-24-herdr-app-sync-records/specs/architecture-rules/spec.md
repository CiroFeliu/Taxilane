## ADDED Requirements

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
