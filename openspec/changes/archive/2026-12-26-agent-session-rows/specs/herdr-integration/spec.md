# Spec Delta

## ADDED Requirements

### Requirement: Reading Herdr's tab titles doesn't slow the list
The desktop app SHALL read the titles of Herdr's tabs at most once per check, and only when a place with several agents has one in Herdr. After a failed read it SHALL keep the titles it knew and wait at least 30 seconds before trying again. The command line SHALL NOT read them.

#### Scenario: One session per worktree
- **WHEN** Herdr reports agents in five worktrees, one in each
- **THEN** the app doesn't ask Herdr for its tabs

#### Scenario: Tabs can't be read
- **WHEN** reading the tabs fails while two Claude sessions run in a worktree
- **THEN** both are shown with their states and their Claude session names, and the tabs aren't asked for again for 30 seconds

#### Scenario: Renamed tab
- **WHEN** the user renames a session's tab in Herdr
- **THEN** its line shows the new title after the next check
