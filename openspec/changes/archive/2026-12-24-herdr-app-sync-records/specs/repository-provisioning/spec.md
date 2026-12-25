## ADDED Requirements

### Requirement: Know whether a worktree was provisioned
The system SHALL mark each worktree it creates or provisions, outside its working tree, as in progress while it works, with the process doing it, and as provisioned once every step has ended. A worktree in progress whose process no longer runs SHALL NOT count as provisioned.

#### Scenario: Process killed midway
- **WHEN** the process provisioning a worktree is killed before it ends
- **THEN** the worktree doesn't count as provisioned

#### Scenario: Mark from an earlier version
- **WHEN** a worktree has the mark an earlier version of Taxilane left, which doesn't say who wrote it
- **THEN** it counts as provisioned

### Requirement: A failed provisioning leaves no mark
A failure or a cancellation SHALL leave a worktree that wasn't provisioned before without a mark, except for a failed post-creation command, which leaves it provisioned. A worktree already provisioned SHALL stay so whatever happens to a later provisioning.

#### Scenario: Creation cancelled midway
- **WHEN** creating a worktree is cancelled while its environment is being prepared
- **THEN** the worktree, if it remains, doesn't count as provisioned

#### Scenario: Failed post-creation command
- **WHEN** a post-creation command fails
- **THEN** the worktree counts as provisioned, so its commands don't run twice

#### Scenario: Later provisioning fails
- **WHEN** provisioning again a worktree that was already provisioned fails
- **THEN** it still counts as provisioned

### Requirement: An interrupted dependency install runs again
When the creation of a `node_modules`, `.venv` or `Pods` folder is killed, cancelled or fails unexpectedly, the next provisioning SHALL create it again instead of taking it as present. The system SHALL NOT delete such a folder unless it replaces it right away, and SHALL leave alone a dependency folder it wasn't creating or that a running process is still creating.

#### Scenario: Killed during npm install
- **WHEN** Taxilane is killed while the Node provider installs a worktree's dependencies, leaving part of `node_modules`, and the worktree is provisioned again
- **THEN** the dependencies are installed again

#### Scenario: Interrupted install without approval
- **WHEN** a worktree has an interrupted `node_modules` and the repository's configuration isn't approved
- **THEN** the folder is kept and the user is told the dependencies need installing

#### Scenario: Folder that was already there
- **WHEN** a worktree has a `node_modules` Taxilane wasn't creating
- **THEN** it is left as it is
