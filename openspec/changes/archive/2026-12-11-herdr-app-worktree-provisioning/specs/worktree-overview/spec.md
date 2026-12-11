## ADDED Requirements

### Requirement: Tell Herdr's and the Herdr app's worktrees apart in a shared folder
When a worktree is inside both Herdr's and the Herdr app's worktrees folders, the system SHALL classify it as created by the Herdr app if the Herdr app is the runner in use, and as created by Herdr otherwise.

#### Scenario: Folder shared by Herdr and the Herdr app
- **WHEN** Herdr and the Herdr app both use `~/.herdr/worktrees` and a worktree is inside it
- **THEN** its row and detail show the Herdr app when the Herdr app is the runner in use, and Herdr otherwise

## MODIFIED Requirements

### Requirement: Show where each worktree comes from
The system SHALL classify every non-main worktree by origin and show it next to the folder name in its row and in its detail: created by Claude Code when its path is inside a `.claude/worktrees/` folder, created by Herdr or by the Herdr app when it is inside that one's worktrees folder, created by Orca when Orca created it, created by Taxilane when it is inside the project's worktrees folder, and "other location" otherwise. The main worktree has no origin label.

#### Scenario: Claude Code worktree
- **WHEN** a worktree's path is inside `<repository>/.claude/worktrees/`
- **THEN** its row and detail show it was created by Claude Code, even if that folder is also inside the project's worktrees folder

#### Scenario: Herdr worktree
- **WHEN** a worktree's path is inside Herdr's worktrees folder, the `directory` of the `[worktrees]` table in Herdr's `config.toml` or `~/.herdr/worktrees` when Herdr's configuration doesn't set it
- **THEN** its row and detail show it was created by Herdr

#### Scenario: Herdr configuration unreadable
- **WHEN** Herdr's configuration file is missing or can't be parsed
- **THEN** `~/.herdr/worktrees` is used as Herdr's worktrees folder and the classification of other worktrees is unaffected

#### Scenario: Herdr app worktree
- **WHEN** a worktree's path is inside the Herdr app's worktrees folder and not inside Herdr's
- **THEN** its row and detail show it was created by the Herdr app

#### Scenario: Orca worktree
- **WHEN** Orca lists a worktree among the ones it created, not among the external worktrees it shows
- **THEN** its row and detail show it was created by Orca

#### Scenario: Orca not running
- **WHEN** Orca can't be asked and a worktree's path is inside the folder where Orca last reported creating worktrees, or `~/orca/workspaces` when it never reported one
- **THEN** its row and detail show it was created by Orca

#### Scenario: Taxilane worktree opened in Orca
- **WHEN** a worktree inside the project's worktrees folder, created by `taxilane new`, is shown in Orca because Taxilane opened it there
- **THEN** its row and detail still show it was created by Taxilane

#### Scenario: Taxilane worktree
- **WHEN** a worktree's path is inside the project's worktrees folder and not inside `.claude/worktrees/`, Herdr's or the Herdr app's worktrees folder, and Orca didn't create it
- **THEN** its row and detail show it was created by Taxilane

#### Scenario: Other location
- **WHEN** a worktree's path is neither inside `.claude/worktrees/`, Herdr's or the Herdr app's worktrees folder nor the project's worktrees folder, and Orca didn't create it
- **THEN** its row and detail show it is in another location
