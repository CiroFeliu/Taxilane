# Spec Delta

## MODIFIED Requirements

### Requirement: Install the taxilane command with the Cask
The Cask SHALL link the desktop app's executable as `taxilane` in Homebrew's `bin` folder, so installing the app also installs the command line tool, and uninstalling removes both. It SHALL NOT install a `shogun` command.

#### Scenario: Command available after install
- **WHEN** the user runs `brew install --cask taxilane`
- **THEN** `taxilane --version` works from a new terminal and prints the installed version

#### Scenario: Transition command after install
- **WHEN** the user runs `shogun --version` after `brew install --cask taxilane`
- **THEN** the shell reports that the command is not found

#### Scenario: Uninstall
- **WHEN** the user runs `brew uninstall --cask taxilane`
- **THEN** the `taxilane` link is removed together with the app

#### Scenario: Upgrade from a version with the transition command
- **WHEN** a user whose installed cask links `shogun` runs `brew upgrade --cask taxilane`
- **THEN** the `shogun` link is removed and `taxilane` keeps working

### Requirement: Existing Homebrew installations move to the new cask
The tap SHALL declare the `shogunai` cask as renamed to `taxilane`, so a user who installed `shogunai` from the old tap gets Taxilane on their next upgrade once they trust the `taxilane` cask, without tapping again and without keeping ShogunAi installed next to it.

#### Scenario: Upgrade from ShogunAi
- **WHEN** a user who installed `shogunai` with `brew tap CiroFeliu/shogunai` runs `brew update && brew trust --cask cirofeliu/taxilane/taxilane && brew upgrade --cask shogunai` after the release
- **THEN** Homebrew installs the `taxilane` cask, `ShogunAi.app` is removed, `Taxilane.app` is in `/Applications`, and `taxilane` works from a new terminal

#### Scenario: Upgrade without trusting the new cask
- **WHEN** that user runs `brew upgrade` without trusting the `taxilane` cask
- **THEN** Homebrew skips the tap and ShogunAi stays installed, which is why every place that tells the user how to move includes the trust step
