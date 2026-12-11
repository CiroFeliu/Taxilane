## ADDED Requirements

### Requirement: The plugin manifest describes the Taxilane it ships with
The Herdr plugin manifest's `version` SHALL be the Taxilane version it ships with, as a plain `X.Y.Z` version, and its `description` SHALL name only what `taxilane hook herdr` does to the worktrees Herdr creates and removes.

#### Scenario: Version in step with Taxilane
- **WHEN** Taxilane `1.3.0` is released
- **THEN** the manifest on the default branch declares `version = "1.3.0"`

#### Scenario: Description without promises
- **WHEN** the plugin card shows the manifest's description
- **THEN** it lists only what the hook provides: local files, secrets, reserved ports, environment file, a Docker Compose project of the worktree's own and capped build daemons on creation, and deleting the merged branch on removal
