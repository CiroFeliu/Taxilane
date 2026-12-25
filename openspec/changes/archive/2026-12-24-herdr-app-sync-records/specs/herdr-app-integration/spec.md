## MODIFIED Requirements

### Requirement: Never mistake a removal by Taxilane for one by the Herdr app
Taxilane SHALL recognise its own removal of a checkout in the Herdr app's worktrees folder until a check of the folder sees the checkout gone, whatever time passed, and by its real path, including a checkout it hasn't finished provisioning. When the removal can't be recorded, it SHALL go ahead, and Taxilane SHALL say so in the desktop app's diagnostics log or, from the command line, on standard error. A checkout inside a repository folder Taxilane can't list SHALL NOT count as removed.

#### Scenario: Removed by Taxilane long before the next check
- **WHEN** the user removes a worktree in the app's folder from the command line, keeping its branch, and opens Taxilane's desktop app days later
- **THEN** the branch is kept

#### Scenario: Folder reached through a symlink
- **WHEN** the app's worktrees folder is a symlink and the user removes one of its worktrees from Taxilane through the symlinked path, keeping its branch
- **THEN** the branch is kept

#### Scenario: Unreadable repository folder
- **WHEN** a repository folder inside the app's worktrees folder can't be listed
- **THEN** none of its checkouts counts as removed and they're checked again once the folder can be read

#### Scenario: Removed while it is being provisioned
- **WHEN** the user removes from Taxilane, keeping its branch, a checkout the current check is still provisioning, and the setting to delete merged branches is on
- **THEN** the branch is kept

#### Scenario: Removal that can't be recorded
- **WHEN** the user removes a worktree in the app's folder and the record of Taxilane's removals can't be written
- **THEN** the worktree is removed and the failure is reported with its reason

#### Scenario: Removal outside the app's folder
- **WHEN** the record can't be written while removing a worktree outside the app's folder, or without the Herdr app installed
- **THEN** the worktree is removed and nothing is reported

## ADDED Requirements

### Requirement: Complete the provisionings that were interrupted
A check of the Herdr app's worktrees folder SHALL provision a new checkout whose provisioning was interrupted. It SHALL leave for a later check one that another running Taxilane process is still provisioning.

#### Scenario: Provisioning interrupted
- **WHEN** Taxilane is quit or killed while it provisions a checkout the app created, for example during `npm install`
- **THEN** the checkout is provisioned after Taxilane's desktop app next starts

#### Scenario: Another Taxilane process is provisioning it
- **WHEN** a check finds a new checkout that `taxilane provision` is still provisioning
- **THEN** the check leaves it alone, and a later one completes it only if that process ended without finishing
