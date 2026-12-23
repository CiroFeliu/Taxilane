# Spec Delta

## MODIFIED Requirements

### Requirement: Machine files covered
The rules of this capability SHALL apply to `projects.json`, `settings.json`, `trust.json` and `multirepos.json` in the user's Taxilane folder (`~/.taxilane`).

#### Scenario: Covered file
- **WHEN** the desktop app or the CLI writes `trust.json`
- **THEN** the write follows the schema version, compatibility, concurrency and unreadable-file rules of this capability

#### Scenario: Files moved from ShogunAi
- **WHEN** only `~/.shogunai/projects.json` exists
- **THEN** it is neither read nor changed, and the project list is empty
