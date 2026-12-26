# Spec Delta

## MODIFIED Requirements

### Requirement: What `taxilane orca sync` reports
`taxilane orca sync` SHALL print `updated <path> in Orca` for each worktree whose card it changed and a one-line warning on standard error for each one it couldn't update, and SHALL say on standard error when Orca isn't running. It SHALL exit with `1` when Orca isn't running, the recorded bases can't be read or any update failed, and `0` otherwise. With `--json`, it SHALL print whether Orca is running, the worktrees updated and the failures.

#### Scenario: Orca not running
- **WHEN** `taxilane orca sync` runs while Orca's desktop app isn't running
- **THEN** it doesn't start Orca, prints that Orca isn't running on standard error and exits with `1`

#### Scenario: Recorded bases can't be read
- **WHEN** `taxilane orca sync` runs while Orca is running and the repository's recorded bases can't be read
- **THEN** it updates no card, prints the reason on standard error and exits with `1`
