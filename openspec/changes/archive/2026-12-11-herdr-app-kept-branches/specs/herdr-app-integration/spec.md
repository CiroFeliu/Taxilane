## MODIFIED Requirements

### Requirement: Delete the merged branch of worktrees the Herdr app removes
When the setting "Delete merged branches of worktrees removed in the Herdr app" is on, and a checkout Taxilane saw in the Herdr app's worktrees folder is gone, and Taxilane didn't remove it, Taxilane SHALL delete its branch only if its repository has a Taxilane project and the branch is merged into the project's main branch, keeping it otherwise, as `taxilane hook herdr` does for Herdr's `worktree.removed`. The setting SHALL be off by default.

#### Scenario: Where the setting lives
- **WHEN** the Herdr app is installed and the user opens the desktop app's Settings
- **THEN** the setting is under Tools, unchecked until the user checks it, and saved in `~/.taxilane/settings.json`

#### Scenario: Setting off
- **WHEN** the setting is off and the user removes a checkout with the app's "Remove worktree"
- **THEN** no branch is deleted and Taxilane stops tracking the checkout

#### Scenario: Merged branch
- **WHEN** the setting is on, the user removes a checkout on `feature/login` with the app's "Remove worktree" and `feature/login` is merged into the main branch
- **THEN** Taxilane deletes `feature/login`

#### Scenario: Unmerged branch
- **WHEN** the setting is on and the removed checkout's branch has commits that aren't merged into the main branch
- **THEN** the branch is kept and the diagnostics log says why

#### Scenario: Removed by Taxilane
- **WHEN** the user removes a worktree in the app's folder from Taxilane, from the desktop app or the command line, and chooses to keep its branch
- **THEN** the branch is kept

#### Scenario: Detached or without a project
- **WHEN** the removed checkout had no branch, or its repository has no Taxilane project
- **THEN** no branch is deleted

#### Scenario: Removed while Taxilane was closed
- **WHEN** the setting is on and the app removes a checkout while Taxilane's desktop app isn't running
- **THEN** its merged branch is deleted after Taxilane's desktop app next starts

## ADDED Requirements

### Requirement: Never mistake a removal by Taxilane for one by the Herdr app
Taxilane SHALL recognise its own removal of a checkout in the Herdr app's worktrees folder until a check of the folder sees the checkout gone, whatever time passed, and by its real path. A checkout inside a repository folder Taxilane can't list SHALL NOT count as removed.

#### Scenario: Removed by Taxilane long before the next check
- **WHEN** the user removes a worktree in the app's folder from the command line, keeping its branch, and opens Taxilane's desktop app days later
- **THEN** the branch is kept

#### Scenario: Folder reached through a symlink
- **WHEN** the app's worktrees folder is a symlink and the user removes one of its worktrees from Taxilane through the symlinked path, keeping its branch
- **THEN** the branch is kept

#### Scenario: Unreadable repository folder
- **WHEN** a repository folder inside the app's worktrees folder can't be listed
- **THEN** none of its checkouts counts as removed and they're checked again once the folder can be read
