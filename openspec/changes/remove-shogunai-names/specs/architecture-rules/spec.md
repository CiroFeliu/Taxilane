# Spec Delta

## ADDED Requirements

### Requirement: ShogunAi's names don't come back
No production source, launcher or package template of the project SHALL contain ShogunAi's names, in any letter case. The check SHALL name the file and the line that does.

#### Scenario: Legacy name added
- **WHEN** a change adds a production source that reads `.shogunai.json`
- **THEN** the architecture tests fail naming the file and the line

#### Scenario: Files that keep the history
- **WHEN** the release notes, the installation guide or an archived change mention ShogunAi
- **THEN** the check ignores them
