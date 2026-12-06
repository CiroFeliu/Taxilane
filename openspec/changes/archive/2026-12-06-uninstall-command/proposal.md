# Proposal

Issue: #359 (https://github.com/CiroFeliu/Taxilane/issues/359)

## Why

Removing Taxilane takes six separate steps today: `taxilane hooks uninstall`, `taxilane guide uninstall` once per agent, `taxilane simulator gradle-init uninstall`, "Remove command-line tool" in the desktop app, the package manager's uninstall and deleting `~/.taxilane` by hand. It's tedious, easy to leave something behind (hooks that call a `taxilane` that no longer exists), and none of it is documented in one place.

## What Changes

- New `taxilane uninstall` command that undoes everything Taxilane added to the user's machine outside its own app files: the user-level Claude Code hooks, the workflow guide blocks in Codex's and Gemini's user instructions files, the Gradle init script, the command-line launcher the desktop app created (and the `PATH` entry it added on Windows) and the `~/.taxilane` folder. It lists what it will remove and asks `[y/N]` unless `--yes` is given, supports `--json`, and is a no-op that exits `0` when nothing is left. It never touches repositories, worktrees or project-level files, and it refuses to run while the desktop app is open.
- A matching "Uninstall Taxilane…" action in the desktop app's preferences, which shows the same list, removes it and quits the app.
- Homebrew cask: a `zap` stanza that quits the app, runs `taxilane uninstall --yes` from the app bundle and trashes `~/.taxilane`, so `brew uninstall --zap --cask taxilane` leaves nothing behind. Plain `brew uninstall` and `brew upgrade` keep the user's setup.
- Scoop manifest: a `pre_uninstall` script that runs `taxilane uninstall --yes` only on `scoop uninstall`, never on `scoop update`.
- winget and the `.msi` can't run a command before uninstalling; the docs tell the user to run `taxilane uninstall` first.
- Docs: an "Uninstall" section in the installation guide, in English and Spanish, with the single command per platform; the CLI reference documents the command.

## Capabilities

### New Capabilities
- `machine-uninstall`: removing everything Taxilane added to the user's machine, from the CLI and the desktop app, and how each installation channel reaches it.

### Modified Capabilities
- `homebrew-cask-distribution`: the cask gains a `zap` stanza that runs the uninstall and removes `~/.taxilane`.
- `windows-package-distribution`: the Scoop manifest runs the uninstall when the app is uninstalled, not when it's updated.

## Impact

- `core`: a new use case that previews and applies the machine uninstall, reusing `ClaudeCodeHooks`, `AgentInstructionsBlock`, `KmpTestWiring` and `CommandLineTool`; the guide agents' file paths move from the CLI into `core` so the app shares them.
- `cli`: argument parsing, help, text and JSON output for `uninstall`, in files of their own.
- `desktopApp`: the preferences action, its confirmation dialog, strings in English and Spanish, and quitting after it.
- Packaging templates: `.github/homebrew/taxilane.rb`, `.github/scoop/taxilane.json`, and the smoke tests that check them.
- Docs: `docs/guide/installation.md`, `docs/guide/installation.es.md`, `docs/guide/cli.md`, `docs/guide/cli.es.md`, roadmap.
