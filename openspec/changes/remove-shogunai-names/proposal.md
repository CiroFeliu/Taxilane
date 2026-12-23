# Proposal

## Why

Taxilane 1.0.0 promised to keep the ShogunAi names working until January 10, 2027, and every notice since then states that date. The first release after it removes them, so the product stops carrying a second name in its readers, commands, packages and notices.

The change can't reach `develop` before **2027-01-11**: anything merged earlier could ship in a release that still promises the old names.

## What Changes

- **BREAKING**: the `shogun` transition command is gone from the app, the CLI zip, the Homebrew cask and the Scoop manifest.
- **BREAKING**: `taxilane migrate` is gone, with the notice every command prints, the line for the agent at session start, the desktop app's leftovers notice and the replacement of old integrations at startup.
- **BREAKING**: nothing is read under a ShogunAi name any more: `~/.shogunai`, `.shogunai.json`, `.shogunai-multirepo.json`, the state files in each worktree's Git folder, `shogun hook` entries, the old Herdr plugin, init scripts, simulators, guide blocks and Orca comments. The old files are left untouched on disk.
- The update notice no longer recognizes installations held by the `shogunai` cask, Scoop manifest or winget id.
- The release workflow stops writing the bucket's `shogunai` manifest, which stays pinned at the last release that migrates. The `shogunai` → `taxilane` cask rename stays for now.
- The installation guide explains how to move from ShogunAi once the transition is over.
- An architecture test stops ShogunAi's names from coming back.

Out of scope:

- The `SHOGUN_*` device variables. Issue #351 removes them, by hand and before the last step of this change (see design, decision 6).
- Removing the pinned `shogunai` manifest and the cask rename. That is a later clean-up, no earlier than 2027-04-10 (design, decision 4).

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `legacy-name-migration`: every requirement is removed, and the capability with them.
- `homebrew-cask-distribution`: the cask installs only `taxilane`; the renamed cask still upgrades.
- `windows-package-distribution`: the Scoop manifest installs only `taxilane`; the `shogunai` manifest is pinned instead of regenerated.
- `command-line-tool`: the CLI zip has no `shogun` script.
- `update-check`: no update commands for installations under the old names, and no ShogunAi note markers.
- `claude-code-hooks`: `shogun hook` entries are no longer recognized as Taxilane's.
- `machine-data-files`: no mention of the move from the ShogunAi folder.
- `architecture-rules`: a new rule keeps ShogunAi's names out of production sources.

## Impact

- **People who already migrated**: nothing to do. A `shogun` link or script the desktop app left can be deleted.
- **People who never ran a 1.x release**: Taxilane starts empty. Their data isn't lost, and the guide says how to recover it (design, decision 2).
- **Code**: `core` (readers, migration use cases, launcher, install channels), `cli` (`LegacyCli`, `LegacyText`, `migrate`), `desktopApp` (startup, notice, translations). `TaxilaneCli.kt` and `AppContainer.kt` are only touched in the last of three pull requests.
- **Packaging**: cask and Scoop templates, release workflow, smoke tests, app resources.
- **External repositories**: neither needs a manual edit now, as long as the Scoop fix ships in the last migrating release (design, decision 4).
- **Docs**: installation, CLI, release and roadmap pages, in English and Spanish, and both READMEs.
