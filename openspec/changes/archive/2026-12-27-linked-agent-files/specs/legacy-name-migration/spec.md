## MODIFIED Requirements

### Requirement: Name the files to commit
The migration SHALL name the files to commit: the repository files it wrote (`.taxilane.json`, `.taxilane-multirepo.json` and a repository's `.claude/settings.json`, or the file of the repository its links end in) and the legacy files it removed, and never a file it didn't change. `taxilane migrate --json` SHALL list the written files in `changedFiles` and the removed ones in `removedFiles`, and keep `renamedFiles` listing the renamed legacy files.

#### Scenario: Files to commit
- **WHEN** the user runs `taxilane migrate --yes` in a repository with `.shogunai.json` and ShogunAi hooks in `.claude/settings.json`
- **THEN** the report asks to commit `.taxilane.json`, `.claude/settings.json` and the removal of `.shogunai.json`

#### Scenario: New file already in place
- **WHEN** the repository has both `.taxilane.json` and `.shogunai.json` and the user runs `taxilane migrate --yes`
- **THEN** the report asks to commit only the removal of `.shogunai.json`

#### Scenario: Only user hooks migrated
- **WHEN** the only leftover is ShogunAi hooks in the user settings
- **THEN** the report asks to commit nothing

#### Scenario: Repository hooks already up to date
- **WHEN** ShogunAi hooks were detected in a repository's `.claude/settings.json` but the file holds only current hooks when the migration reaches it
- **THEN** the migration doesn't write the file and the report doesn't ask to commit it

#### Scenario: Home folder that is a repository
- **WHEN** the home folder is a Git repository whose `.claude/settings.json`, which is also the user settings, has ShogunAi hooks, and the user runs `taxilane migrate --yes` there
- **THEN** the report asks to commit `.claude/settings.json`

#### Scenario: Versioned home folder with settings linked outside it
- **WHEN** the home folder is a Git repository, the user settings are a link to a file outside it with ShogunAi hooks, and the user runs `taxilane migrate --yes` there
- **THEN** the hooks are migrated and the report doesn't ask to commit that file

#### Scenario: Linked settings
- **WHEN** a repository's `.claude/settings.json` is a link to its `config/claude.json`, which has ShogunAi hooks, and the user runs `taxilane migrate --yes`
- **THEN** the report asks to commit `config/claude.json` and not `.claude/settings.json`
