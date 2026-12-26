# Spec Delta

## MODIFIED Requirements

### Requirement: An interrupted dependency install runs again
When the creation of a `node_modules`, `.venv` or `Pods` folder is killed, is cancelled or fails, and leaves the folder behind, the next provisioning SHALL create it again instead of taking it as present. The system SHALL NOT delete such a folder unless it replaces it right away, and SHALL leave alone a dependency folder it wasn't creating or that a running process is still creating.

#### Scenario: Killed during npm install
- **WHEN** Taxilane is killed while the Node provider installs a worktree's dependencies, leaving part of `node_modules`, and the worktree is provisioned again
- **THEN** the dependencies are installed again

#### Scenario: First install fails
- **WHEN** the first `pnpm install` of a worktree exits with an error, leaving part of `node_modules`, and the worktree is provisioned again
- **THEN** the dependencies are installed again

#### Scenario: Installed by hand after a failure that left nothing
- **WHEN** cloning a worktree's `Pods` fails and leaves no folder, the user runs `pod install`, and the worktree is provisioned again
- **THEN** the user's `Pods` is left as it is

#### Scenario: Interrupted install without approval
- **WHEN** a worktree has an interrupted `node_modules` and the repository's configuration isn't approved
- **THEN** the folder is kept and the user is told the dependencies need installing

#### Scenario: Folder that was already there
- **WHEN** a worktree has a `node_modules` Taxilane wasn't creating
- **THEN** it is left as it is
