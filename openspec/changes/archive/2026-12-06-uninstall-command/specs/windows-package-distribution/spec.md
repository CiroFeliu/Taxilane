# Spec Delta

## ADDED Requirements

### Requirement: Uninstalling with Scoop removes everything Taxilane added
The Scoop manifest SHALL run `taxilane uninstall --yes` before Scoop removes the app when the command is `scoop uninstall`, and SHALL NOT run it on `scoop update`.

#### Scenario: Scoop uninstall
- **GIVEN** Taxilane installed with Scoop, with its Claude Code hooks, guide blocks, Gradle init script and `~/.taxilane`
- **WHEN** the user runs `scoop uninstall taxilane`
- **THEN** the app, its shims and all of those are gone

#### Scenario: Scoop update keeps the setup
- **WHEN** the user runs `scoop update taxilane`
- **THEN** the hooks, guide blocks, init script and `~/.taxilane` are kept
