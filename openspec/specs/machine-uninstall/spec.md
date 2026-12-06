# machine-uninstall Specification

## Purpose

Lets a user remove everything Taxilane added to their machine with one command or one action in the desktop app, and lets each installation channel reach it, so uninstalling never leaves hooks, guide blocks, scripts, launchers or data behind.

## Requirements

### Requirement: What the uninstall removes
`taxilane uninstall` SHALL remove, when present: Taxilane's entries in the user-level Claude Code settings, the Taxilane guide block in Codex's and Gemini's user instructions files, the Gradle init script, the command-line launcher the desktop app created together with the `PATH` entry it added, and the user's Taxilane folder (`~/.taxilane`). The folder SHALL be removed last.

#### Scenario: Everything installed is removed
- **GIVEN** a machine with Taxilane's user-level Claude Code hooks, the guide block in Codex's and Gemini's instructions files, the Gradle init script, the launcher the app created and `~/.taxilane`
- **WHEN** the user runs `taxilane uninstall --yes`
- **THEN** none of them is left, the rest of each edited file is kept as it was, and the command exits `0`

#### Scenario: Only what is present is listed
- **GIVEN** a machine where only the Claude Code hooks and `~/.taxilane` exist
- **WHEN** the user runs `taxilane uninstall`
- **THEN** the list names only those two items

#### Scenario: Windows launcher and PATH entry
- **GIVEN** a Windows machine where the app created its `taxilane.cmd` launcher and added its folder to the user's `PATH`
- **WHEN** the user runs `taxilane uninstall --yes`
- **THEN** the launcher is deleted and its folder is no longer in the user's `PATH`

### Requirement: The uninstall leaves the rest alone
The uninstall SHALL NOT touch repositories, worktrees, project-level Claude Code settings, project instruction files, a launcher it didn't create (such as the one Homebrew or Scoop links), Git or tool configuration, or any file outside the items it lists. Tools Taxilane integrates with through their own plugin systems SHALL be mentioned with the command that removes them, not changed.

#### Scenario: A package manager's launcher is kept
- **GIVEN** Taxilane installed with the Homebrew cask, which links `taxilane` to the app's launcher
- **WHEN** the user runs `taxilane uninstall --yes`
- **THEN** Homebrew's link is still there and the list didn't mention a launcher

#### Scenario: Project files are kept
- **GIVEN** a repository with Taxilane hooks in its `.claude/settings.json` and a guide block in its `AGENTS.md`
- **WHEN** the user runs `taxilane uninstall --yes` inside it
- **THEN** both files are unchanged

#### Scenario: Herdr's plugin is mentioned, not removed
- **GIVEN** Taxilane's Herdr plugin is installed
- **WHEN** the user runs `taxilane uninstall`
- **THEN** the output says the plugin stays and gives the Herdr command that removes it, and no Herdr command that writes is run

### Requirement: Confirmation before removing
Without `--yes` (or `-y`), `taxilane uninstall` SHALL print what it will remove, one item per line with its path, and ask `[y/N]`; any answer other than yes SHALL write nothing.

#### Scenario: Answered no
- **WHEN** the user runs `taxilane uninstall` and answers `n`
- **THEN** the items were listed, nothing is removed, the output says nothing was removed, and the command exits `0`

#### Scenario: Confirmed with --yes
- **WHEN** the user runs `taxilane uninstall --yes`
- **THEN** it lists the items and removes them without asking

### Requirement: Running it again is a no-op
When nothing Taxilane added is left, `taxilane uninstall` SHALL say so, remove nothing, create nothing, and exit `0`, with or without `--yes`.

#### Scenario: Second run
- **GIVEN** `taxilane uninstall --yes` already ran
- **WHEN** the user runs `taxilane uninstall --yes` again
- **THEN** it says there is nothing to remove, `~/.taxilane` still doesn't exist, and it exits `0`

### Requirement: Machine-readable output
With `--json`, `taxilane uninstall` SHALL print one JSON object with whether it applied the removal and one entry per item (its kind, path and outcome, plus the error when it failed), and the notes about tools it left alone. Without `--yes` it SHALL only report what it would remove, without asking.

#### Scenario: Preview as JSON
- **WHEN** the user runs `taxilane uninstall --json`
- **THEN** it prints the items with `"applied": false`, removes nothing and doesn't ask

#### Scenario: Removal as JSON
- **WHEN** the user runs `taxilane uninstall --json --yes`
- **THEN** it removes the items and prints them with `"applied": true` and each item's outcome

### Requirement: Failures don't stop the rest
When one item can't be removed, the uninstall SHALL still try the others, report each failure with its path and reason, and exit `1`.

#### Scenario: Unreadable Claude Code settings
- **GIVEN** the user-level Claude Code settings file isn't valid JSON and the Gradle init script and `~/.taxilane` exist
- **WHEN** the user runs `taxilane uninstall --yes`
- **THEN** the init script and `~/.taxilane` are removed, the settings file is unchanged, the failure names it, and the command exits `1`

### Requirement: Not while the desktop app is open
`taxilane uninstall` SHALL refuse to run while the desktop app is open, telling the user to quit it or to use the app's own uninstall action, remove nothing, and exit `1`.

#### Scenario: App open
- **GIVEN** the desktop app is running
- **WHEN** the user runs `taxilane uninstall --yes`
- **THEN** it removes nothing, says to quit the app first or use "Uninstall Taxilane…" in its preferences, and exits `1`

### Requirement: Uninstall from the desktop app
The app's preferences SHALL offer "Uninstall Taxilane…", which shows the same items as the command and, once confirmed, removes them and quits the app. When an item can't be removed the app SHALL stay open and show which one and why.

#### Scenario: Confirmed in the app
- **WHEN** the user chooses "Uninstall Taxilane…" and confirms
- **THEN** the listed items are removed and the app quits without writing to `~/.taxilane` again

#### Scenario: Cancelled in the app
- **WHEN** the user chooses "Uninstall Taxilane…" and cancels
- **THEN** nothing is removed and the app stays open

#### Scenario: A failure in the app
- **GIVEN** the user-level Claude Code settings file isn't valid JSON
- **WHEN** the user confirms "Uninstall Taxilane…"
- **THEN** the app stays open and shows that the settings file couldn't be changed

### Requirement: Documented in the installation guide
The installation guide SHALL have an "Uninstall" section, in English and Spanish, with the command that removes everything on each installation channel: Homebrew, Scoop, winget, the `.msi`, the `.deb` and the `.zip`.

#### Scenario: Reading the guide
- **WHEN** a user opens the installation guide in either language
- **THEN** its "Uninstall" section gives one command per channel, and for winget, the `.msi`, the `.deb` and the `.zip` it says to run `taxilane uninstall` before removing the app
