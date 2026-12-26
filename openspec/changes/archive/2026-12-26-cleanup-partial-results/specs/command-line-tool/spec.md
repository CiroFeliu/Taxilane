## MODIFIED Requirements

### Requirement: Clean up worktrees from the command line
`taxilane clean` SHALL select the same worktrees as the desktop app's cleanup (clean and merged, or with a missing folder; never the main or a locked one) and only list them. With `--yes` it SHALL remove them, and with `--delete-branches` also delete their local branches when merged, reporting what was removed, kept and failed. A kept branch SHALL be reported with its reason: not merged, or what stopped Git from checking or deleting it.

#### Scenario: Without confirmation
- **WHEN** the user runs `taxilane clean` and two worktrees qualify
- **THEN** both are listed, nothing is removed, and the output says to add `--yes`

#### Scenario: With confirmation
- **WHEN** the user runs `taxilane clean --yes --delete-branches`
- **THEN** the listed worktrees are removed, their merged branches deleted, and the result is reported

#### Scenario: Nothing to clean
- **WHEN** no worktree qualifies
- **THEN** the command says so and exits with code 0

#### Scenario: A removal fails
- **WHEN** removing one of the worktrees fails
- **THEN** the others are still removed, the failure is reported on standard error and the command exits with code 1

#### Scenario: A branch can't be checked
- **WHEN** the user runs `taxilane clean --yes --delete-branches` and checking a branch runs out of time
- **THEN** every removed worktree is reported, that branch is reported as kept with the reason, the options for the removed worktrees still run, and the command exits with code 0
