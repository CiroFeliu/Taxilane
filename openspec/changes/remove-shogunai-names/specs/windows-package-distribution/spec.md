# Spec Delta

## MODIFIED Requirements

### Requirement: Install with Scoop
The system SHALL offer a Scoop bucket `CiroFeliu/scoop-taxilane` with a `taxilane` manifest that installs the app from the release's `.msi` without running the Windows installer, adds a Start menu shortcut, and provides a `taxilane` command that runs the CLI with the runtime bundled in the app.

#### Scenario: Fresh install
- **WHEN** a Windows user runs `scoop bucket add taxilane https://github.com/CiroFeliu/scoop-taxilane` followed by `scoop install taxilane`
- **THEN** Scoop downloads the latest release's `.msi`, verifies its `sha256`, extracts the app without administrator rights and adds a Taxilane shortcut to the Start menu

#### Scenario: Command without Java
- **WHEN** the user runs `taxilane --version` in a new terminal after `scoop install taxilane`, on a machine without Java
- **THEN** it prints the installed version

#### Scenario: Uninstall
- **WHEN** the user runs `scoop uninstall taxilane`
- **THEN** the app, its shortcut and the `taxilane` command are removed

### Requirement: Update the Scoop manifest on every release
The release workflow SHALL regenerate `bucket/taxilane.json` in `CiroFeliu/scoop-taxilane` from the manifest template versioned in `CiroFeliu/Taxilane` every time a release is published, with the new version and the `.msi`'s `sha256`, and commit and push it. It SHALL NOT change `bucket/shogunai.json`.

#### Scenario: Release published
- **WHEN** the release workflow publishes a release with its `.msi`
- **THEN** a job computes the `.msi`'s `sha256`, renders the template with the version and the checksum, and pushes the change to the bucket

#### Scenario: Installer missing
- **WHEN** the job runs and the `.msi` can't be downloaded from the release
- **THEN** the job fails visibly without modifying the bucket

#### Scenario: Re-run without changes
- **WHEN** the job runs again for a version already in the manifest
- **THEN** no commit is created and the job finishes without error

#### Scenario: Bucket authentication fails
- **WHEN** the token used to write to the bucket is invalid or expired
- **THEN** the job fails visibly, without affecting the published release or the other package managers

#### Scenario: Old manifest left alone
- **WHEN** the release workflow publishes a release after the transition
- **THEN** its commit to the bucket changes only `bucket/taxilane.json`

### Requirement: Existing Scoop installations keep upgrading
The bucket's `shogunai` manifest SHALL stay at the last release that migrates a ShogunAi setup. Its notes SHALL tell the user to run `taxilane migrate` and then move to the `taxilane` manifest with `scoop uninstall shogunai` and `scoop install taxilane`. Uninstalling it SHALL keep `~/.taxilane`.

#### Scenario: Update from ShogunAi
- **WHEN** a user who installed `shogunai` from the renamed bucket runs `scoop update shogunai` after the transition
- **THEN** Scoop installs the last release that migrates, `taxilane migrate` works from a new terminal, and Scoop shows the note about migrating and moving to the `taxilane` manifest

#### Scenario: Moving to the taxilane manifest
- **GIVEN** the pinned `shogunai` manifest installed and a setup in `~/.taxilane`
- **WHEN** the user runs `scoop uninstall shogunai` and `scoop install taxilane`
- **THEN** the latest Taxilane is installed and it lists the same projects
