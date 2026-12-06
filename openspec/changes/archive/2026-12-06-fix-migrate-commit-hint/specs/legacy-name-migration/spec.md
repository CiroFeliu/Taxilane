## MODIFIED Requirements

### Requirement: Migrate every leftover
`taxilane migrate` and the desktop app's "Migrate" action SHALL show the planned steps and ask for confirmation, unless `--yes` is given, then clean every leftover they can: move `~/.shogunai` as the startup move does or, when both folders exist, delete it; rename the current repository's legacy files; replace the legacy hooks of the user settings and the current repository, the Herdr plugin, the init scripts and the launcher; and move `ShogunAi.app` to the Trash.

#### Scenario: Full migration
- **WHEN** the user runs `taxilane migrate --yes` with `~/.shogunai`, the current repository's `.shogunai.json` and legacy user hooks
- **THEN** `~/.taxilane` holds the old folder's files, the repository has `.taxilane.json` and no `.shogunai.json`, the user settings have only `taxilane hook` commands, and the command reports each step and says that `.taxilane.json` and the removal of `.shogunai.json` must be committed

#### Scenario: Both folders exist
- **WHEN** `~/.taxilane` and `~/.shogunai` both exist and the user confirms the migration
- **THEN** `~/.shogunai` is deleted and `~/.taxilane` is unchanged

#### Scenario: Old Homebrew package
- **WHEN** Homebrew holds the app as the `shogunai` cask
- **THEN** the migration shows `brew update && brew trust --cask cirofeliu/taxilane/taxilane && brew upgrade --cask shogunai` and runs nothing for it

#### Scenario: Declined
- **WHEN** the user answers no to the confirmation
- **THEN** nothing is changed

#### Scenario: JSON mode without confirmation
- **WHEN** the user runs `taxilane migrate --json` without `--yes`
- **THEN** it asks nothing, changes nothing and reports the planned steps as JSON

## ADDED Requirements

### Requirement: Migrated hooks are up to date
Replacing the legacy hooks of a settings file during `taxilane migrate` or the desktop app's "Migrate" action SHALL also bring that file's Taxilane hooks up to date with the current version, as installing them does, so that checking its hooks right after the migration reports them installed. The plan shown before confirming SHALL say so.

#### Scenario: User hooks renamed at startup
- **WHEN** the desktop app renamed the user settings' ShogunAi hooks at startup and they lack hooks of the current version, and the user runs `taxilane migrate --yes` or the desktop app's "Migrate" action
- **THEN** `taxilane hooks status` reports the user hooks installed

#### Scenario: Repository hooks from an older ShogunAi release
- **WHEN** the repository's `.claude/settings.json` has ShogunAi hooks without the `PreToolUse` entries of the current version, and the user runs `taxilane migrate --yes`
- **THEN** the file has only `taxilane hook` commands, `taxilane hooks status --project` reports the hooks installed, and the migration reports that nothing is left

### Requirement: Name the files to commit
The migration SHALL name the files to commit: the repository files it wrote (`.taxilane.json`, `.taxilane-multirepo.json` and a repository's `.claude/settings.json`) and the legacy files it removed, and never a file it didn't change. `taxilane migrate --json` SHALL list the written files in `changedFiles` and the removed ones in `removedFiles`, and keep `renamedFiles` listing the renamed legacy files.

#### Scenario: Files to commit
- **WHEN** the user runs `taxilane migrate --yes` in a repository with `.shogunai.json` and ShogunAi hooks in `.claude/settings.json`
- **THEN** the report asks to commit `.taxilane.json`, `.claude/settings.json` and the removal of `.shogunai.json`

#### Scenario: New file already in place
- **WHEN** the repository has both `.taxilane.json` and `.shogunai.json` and the user runs `taxilane migrate --yes`
- **THEN** the report asks to commit only the removal of `.shogunai.json`

#### Scenario: Only user hooks migrated
- **WHEN** the only leftover is ShogunAi hooks in the user settings
- **THEN** the report asks to commit nothing
