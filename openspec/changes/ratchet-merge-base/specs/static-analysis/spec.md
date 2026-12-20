## MODIFIED Requirements

### Requirement: Baselines only shrink
A change SHALL NOT add an entry to a baseline: on a pull request, the build SHALL compare each baseline with the one in the merge-base of the change and its base branch, and fail naming every entry that is new.

#### Scenario: Baseline regenerated to hide a finding
- **WHEN** a pull request regenerates a module's baseline so that it gains an entry for a new long method
- **THEN** the ratchet check fails naming the module and the new entry

#### Scenario: Baseline entries removed
- **WHEN** a pull request removes entries from a baseline because their findings were fixed
- **THEN** the ratchet check reports nothing for them

#### Scenario: Entries removed in the base afterwards
- **WHEN** the base branch removes entries from a baseline and the change, which still has them, hasn't merged it
- **THEN** the ratchet check reports nothing for them
