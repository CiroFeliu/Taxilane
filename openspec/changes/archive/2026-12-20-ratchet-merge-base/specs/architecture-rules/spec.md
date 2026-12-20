## ADDED Requirements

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

## MODIFIED Requirements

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
