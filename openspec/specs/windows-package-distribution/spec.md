# windows-package-distribution Specification

## Purpose
Lets Windows users install and update the app with winget and Scoop, kept in sync with every published release.

## Requirements

### Requirement: Install with winget
The system SHALL publish Taxilane in winget's community repository as `CiroFeliu.Taxilane`, installing the `.msi` of the corresponding GitHub Release.

#### Scenario: Fresh install
- **WHEN** a Windows user runs `winget install CiroFeliu.Taxilane`
- **THEN** winget downloads the latest release's `.msi`, verifies its `sha256` and installs the app

#### Scenario: Upgrade
- **WHEN** a user with an earlier version installed through winget or the `.msi` runs `winget upgrade CiroFeliu.Taxilane`
- **THEN** the newer version replaces the installed one, leaving a single Taxilane in the installed apps list

#### Scenario: Installed as ShogunAi
- **WHEN** a user with ShogunAi installed through `CiroFeliu.ShogunAi` or its `.msi` runs `winget install CiroFeliu.Taxilane`
- **THEN** Taxilane replaces ShogunAi, leaving a single app in the installed apps list

### Requirement: Update the winget package on every release
The release workflow SHALL open a pull request to `microsoft/winget-pkgs` with the new version's manifest every time a release is published, after the release is public, without blocking the other package managers.

#### Scenario: Release published
- **WHEN** the release workflow publishes a release with its `.msi`
- **THEN** a job opens a pull request to `microsoft/winget-pkgs` updating `CiroFeliu.Taxilane` to that version and that `.msi`

#### Scenario: winget update fails
- **WHEN** the winget job fails, e.g. because its token is invalid
- **THEN** the job fails visibly in GitHub Actions, the release stays published and the Homebrew and Scoop updates still run

#### Scenario: Package not in winget yet
- **WHEN** a release is published while `CiroFeliu.Taxilane` isn't in winget's repository
- **THEN** the job logs a warning, opens no pull request and finishes without error

### Requirement: Install with Scoop
The system SHALL offer a Scoop bucket `CiroFeliu/scoop-taxilane` with a `taxilane` manifest that installs the app from the release's `.msi` without running the Windows installer, adds a Start menu shortcut, and provides a `taxilane` command and, during the transition, the `shogun` transition command, both running the CLI with the runtime bundled in the app.

#### Scenario: Fresh install
- **WHEN** a Windows user runs `scoop bucket add taxilane https://github.com/CiroFeliu/scoop-taxilane` followed by `scoop install taxilane`
- **THEN** Scoop downloads the latest release's `.msi`, verifies its `sha256`, extracts the app without administrator rights and adds a Taxilane shortcut to the Start menu

#### Scenario: Command without Java
- **WHEN** the user runs `taxilane --version` in a new terminal after `scoop install taxilane`, on a machine without Java
- **THEN** it prints the installed version

#### Scenario: Uninstall
- **WHEN** the user runs `scoop uninstall taxilane`
- **THEN** the app, its shortcut and the `taxilane` and `shogun` commands are removed

### Requirement: Update the Scoop manifest on every release
The release workflow SHALL regenerate `bucket/taxilane.json` in `CiroFeliu/scoop-taxilane` from the manifest template versioned in `CiroFeliu/Taxilane` every time a release is published, with the new version and the `.msi`'s `sha256`, and commit and push it. During the transition it SHALL regenerate `bucket/shogunai.json` from the same template too.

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

### Requirement: In-place MSI upgrades
Every `.msi` the release builds SHALL declare the same Windows Installer upgrade code as ShogunAi's, so installing a newer one replaces the installed version, ShogunAi included.

#### Scenario: Newer msi over an older one
- **WHEN** a user with Taxilane installed from a release's `.msi` installs a later release's `.msi`
- **THEN** the earlier version is removed and only the later one remains installed

#### Scenario: Taxilane msi over ShogunAi
- **WHEN** a user with ShogunAi installed from a release's `.msi` installs Taxilane's `.msi`
- **THEN** ShogunAi is removed and only Taxilane remains installed

### Requirement: Existing Scoop installations keep upgrading
During the transition, the bucket's `shogunai` manifest SHALL install the latest Taxilane release, so `scoop update shogunai` keeps working. Its notes SHALL tell the user to run `taxilane migrate` and then move to the `taxilane` manifest with `scoop uninstall shogunai` and `scoop install taxilane`. Uninstalling it SHALL keep `~/.taxilane`.

#### Scenario: Update from ShogunAi
- **WHEN** a user who installed `shogunai` from the renamed bucket runs `scoop update shogunai` after the release
- **THEN** Scoop installs Taxilane, `taxilane` and `shogun` work from a new terminal, and Scoop shows the note about moving to the `taxilane` manifest

#### Scenario: Moving to the taxilane manifest
- **GIVEN** the latest `shogunai` manifest installed and a setup in `~/.taxilane`
- **WHEN** the user runs `scoop uninstall shogunai` and `scoop install taxilane`
- **THEN** the latest Taxilane is installed and it lists the same projects

### Requirement: Uninstalling with Scoop removes everything Taxilane added
The `taxilane` Scoop manifest SHALL run `taxilane uninstall --yes` before Scoop removes the app when the command is `scoop uninstall`, and SHALL NOT run it on `scoop update`.

#### Scenario: Scoop uninstall
- **GIVEN** Taxilane installed with Scoop, with its Claude Code hooks, guide blocks, Gradle init script and `~/.taxilane`
- **WHEN** the user runs `scoop uninstall taxilane`
- **THEN** the app, its shims and all of those are gone

#### Scenario: Scoop update keeps the setup
- **WHEN** the user runs `scoop update taxilane`
- **THEN** the hooks, guide blocks, init script and `~/.taxilane` are kept

### Requirement: The winget job only runs verified code
The job that updates the winget package SHALL run no code from a branch, a movable tag or an unspecified version. It SHALL check any tool it downloads against a checksum kept in this repository before running it, and SHALL give the winget token only to the step that opens the pull request, after that check.

#### Scenario: Expected download
- **WHEN** the downloaded tool matches the checksum in the repository
- **THEN** the job runs it and opens the pull request

#### Scenario: Altered download
- **WHEN** the downloaded tool doesn't match the checksum
- **THEN** the job fails without running the tool, and no step has received the winget token

#### Scenario: New version of the tool published
- **WHEN** the tool's authors publish a newer version
- **THEN** releases keep using the version in the repository until a pull request changes it with its checksum
