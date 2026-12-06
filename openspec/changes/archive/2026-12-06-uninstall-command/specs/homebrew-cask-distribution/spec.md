# Spec Delta

## ADDED Requirements

### Requirement: Zapping the cask removes everything Taxilane added
The cask SHALL declare a `zap` stanza that quits the app, runs `taxilane uninstall --yes` from the installed app and trashes `~/.taxilane`, so `brew uninstall --zap --cask taxilane` leaves nothing Taxilane added. `brew uninstall --cask taxilane` without `--zap`, `brew upgrade` and `brew reinstall` SHALL NOT run the uninstall.

#### Scenario: Zap
- **GIVEN** Taxilane installed with the cask, with its Claude Code hooks, guide blocks, Gradle init script and `~/.taxilane`
- **WHEN** the user runs `brew uninstall --zap --cask taxilane`
- **THEN** the app, the `taxilane` link and all of those are gone

#### Scenario: Upgrade keeps the setup
- **WHEN** the user runs `brew upgrade --cask taxilane`
- **THEN** the hooks, guide blocks, init script and `~/.taxilane` are kept

#### Scenario: The app was already removed
- **GIVEN** a Homebrew version that removes the app before running the zap stanza
- **WHEN** the user runs `brew uninstall --zap --cask taxilane`
- **THEN** the zap doesn't fail, and `~/.taxilane` is still trashed
