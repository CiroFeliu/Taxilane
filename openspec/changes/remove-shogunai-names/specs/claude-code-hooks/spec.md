# Spec Delta

## MODIFIED Requirements

### Requirement: Installing is idempotent and updates old hooks
A hook SHALL be recognized as Taxilane's when its command starts with `taxilane hook `. Installing again SHALL NOT duplicate them, and SHALL replace Taxilane hooks that differ from the current version's, in their command, their tool matcher or their filter, and add the ones missing.

#### Scenario: Installed twice
- **WHEN** the user runs `taxilane hooks install --yes` twice
- **THEN** each Taxilane hook appears once

#### Scenario: Older installation
- **WHEN** the settings have Taxilane's `SessionStart` hook from an older version but no `Stop` hook
- **THEN** installing adds the `Stop` hook and leaves a single `SessionStart` hook

#### Scenario: Installation without the desktop turn hook
- **WHEN** the settings have every Taxilane hook of the previous version and no `PreToolUse` hook
- **THEN** `taxilane hooks status` says they are outdated naming `PreToolUse`, and installing adds it

#### Scenario: Filter changed by hand
- **WHEN** Taxilane's `PreToolUse` hook has no filter
- **THEN** the hooks read as outdated and installing restores the filter, keeping a single `PreToolUse` hook from Taxilane

#### Scenario: Hooks installed under ShogunAi
- **WHEN** the settings only have hooks with commands starting with `shogun hook ` and the user runs `taxilane hooks install --yes`
- **THEN** Taxilane's hooks are added, and the `shogun hook` entries are kept like any other tool's

#### Scenario: Uninstalling hooks from ShogunAi
- **WHEN** the settings have hooks with commands starting with `shogun hook ` and the user runs `taxilane hooks uninstall --yes`
- **THEN** those hooks are kept

### Requirement: Writing keeps the settings' formatting
Whenever the system writes a Claude Code settings file to install or uninstall hooks, every setting and every hook event it doesn't change SHALL keep its exact text, and the events it adds or changes SHALL be written with the indentation the file already uses. The file's final newline, or its absence, SHALL be kept. A file that doesn't exist yet SHALL be written with two-space indentation and a final newline.

#### Scenario: Four-space settings
- **WHEN** a repository's `.claude/settings.json` is indented with four spaces, has a `permissions` block written on one line and outdated Taxilane hooks, and the user runs `taxilane hooks install --project --yes`
- **THEN** the `permissions` line is unchanged, and the only changed lines are the hook entries it updated or added, indented with four spaces

#### Scenario: Installing one missing event
- **WHEN** the settings have every Taxilane hook but `Notification` and the user runs `taxilane hooks install --yes`
- **THEN** the diff of the file only adds the `Notification` entry
