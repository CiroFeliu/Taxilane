# Spec Delta

## REMOVED Requirements

### Requirement: Runners are constructed only in the engine
**Reason**: Its exception list is gone, and with it the scenario about removing entries from the list.
**Migration**: Replaced by "Only the engine constructs runners", the same rule with no exceptions.

## ADDED Requirements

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
