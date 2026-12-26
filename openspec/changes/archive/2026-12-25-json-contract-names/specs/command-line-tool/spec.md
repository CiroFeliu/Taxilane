## ADDED Requirements

### Requirement: A field has one type across related commands
A field of the same object SHALL have the same type in the JSON outputs of related commands: those about a multirepo and its groups, and those that read worktrees (`status`, `overlap` and `base`). The differences 1.4.1 published SHALL stay as they are, on an exception list that matches them exactly.

#### Scenario: Same name with another type
- **WHEN** a change makes `multirepo list --json` print a string in `repos` entries' `project`, which is a boolean in `multirepo show --json`
- **THEN** the tests fail naming the field, the outputs and the type it has in each

#### Scenario: New multirepo output
- **WHEN** a change adds the JSON output of another `multirepo` command without covering it
- **THEN** the tests fail naming it

#### Scenario: Difference corrected
- **WHEN** a difference on the exception list no longer exists
- **THEN** the tests fail until it is removed from the list
