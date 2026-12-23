# Spec Delta

## MODIFIED Requirements

### Requirement: Update instructions for each way of installing
The notice SHALL detect how the app was installed and remind the user of the matching way to update: the Homebrew command, the Scoop command, the winget command, or the installer to download for the platform. Commands SHALL be shown with a copy action and installers with a download action; the app SHALL NOT run a command or install anything itself. When the way can't be detected, it SHALL offer the release page of `CiroFeliu/Taxilane`.

#### Scenario: Homebrew
- **WHEN** the app was installed with the Homebrew cask
- **THEN** the notice reminds the user to run `brew upgrade --cask taxilane`, with a copy action

#### Scenario: Homebrew installation from ShogunAi
- **WHEN** Homebrew only holds the `shogunai` cask
- **THEN** the notice offers to download the `.dmg`, as for any app Homebrew doesn't hold as `taxilane`

#### Scenario: Scoop
- **WHEN** the app was installed with Scoop's `taxilane` manifest
- **THEN** the notice reminds the user to run `scoop update taxilane`

#### Scenario: Scoop installation from ShogunAi
- **WHEN** the app runs from Scoop's `shogunai` app folder
- **THEN** the notice offers to download the new `.msi`, as for any app outside Scoop's `taxilane` folder

#### Scenario: winget
- **WHEN** the app runs on Windows, outside Scoop, and winget lists `CiroFeliu.Taxilane` as installed
- **THEN** the notice reminds the user to run `winget upgrade CiroFeliu.Taxilane`

#### Scenario: winget installation from ShogunAi
- **WHEN** the app runs on Windows, outside Scoop, and winget lists `CiroFeliu.ShogunAi` and not `CiroFeliu.Taxilane`
- **THEN** the notice offers to download the new `.msi`

#### Scenario: Windows installer without winget
- **WHEN** the app runs on Windows, outside Scoop, and winget isn't available or doesn't list it
- **THEN** the notice offers to download the new `.msi`

#### Scenario: macOS without Homebrew
- **WHEN** the app was installed from a `.dmg` on an Apple Silicon Mac
- **THEN** the notice offers to download the new `-arm64.dmg`

#### Scenario: Linux package
- **WHEN** the app was installed from the `.deb`
- **THEN** the notice offers to download the new `.deb` and shows the command to install it after downloading

### Requirement: Releases come from the renamed repository
The update check SHALL ask GitHub for the releases of `CiroFeliu/Taxilane`. Release notes SHALL be read from the Taxilane markers of the release body, without showing any marker.

#### Scenario: Release body with both markers
- **WHEN** a release body has the notes inside the Taxilane markers with ShogunAi's markers nested in them
- **THEN** the dialog shows the notes without any marker

#### Scenario: Release published as ShogunAi
- **WHEN** a release body only has ShogunAi's note markers
- **THEN** it is shown like any release without Taxilane's markers, and the markers aren't shown

## REMOVED Requirements

### Requirement: Move installations made under the old names
**Reason**: The transition from the ShogunAi names ended on January 10, 2027.
**Migration**: Homebrew moves the `shogunai` cask to `taxilane` by itself on upgrade, and the pinned Scoop manifest installs a release that still shows how to move.
