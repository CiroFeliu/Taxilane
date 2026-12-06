## ADDED Requirements

### Requirement: Writing keeps the settings' formatting
Whenever the system writes a Claude Code settings file to install, uninstall or migrate hooks, every setting and every hook event it doesn't change SHALL keep its exact text, and the events it adds or changes SHALL be written with the indentation the file already uses. The file's final newline, or its absence, SHALL be kept. A file that doesn't exist yet SHALL be written with two-space indentation and a final newline.

#### Scenario: Four-space settings
- **WHEN** a repository's `.claude/settings.json` is indented with four spaces, has a `permissions` block written on one line and ShogunAi hooks, and the user runs `taxilane migrate --yes`
- **THEN** the `permissions` line is unchanged, and the only changed lines are the hook entries the migration renamed or added, indented with four spaces

#### Scenario: Installing one missing event
- **WHEN** the settings have every Taxilane hook but `Notification` and the user runs `taxilane hooks install --yes`
- **THEN** the diff of the file only adds the `Notification` entry
