# Proposal

## Why

The packaged smoke test is now the only check between a release branch and its users, and it leaves gaps the manual rehearsal used to cover. It never opens the installed app's window, so an app that can't open would pass every check. It doesn't look at the result of `taxilane doctor`, runs none of the hooks as Claude Code's settings have them, and never uninstalls what the app installed from a `.dmg`, `.msi` or `.deb`. The Homebrew Cask job can also skip `brew trust` because of a race (#463).

## What Changes

- The smoke test opens the installed app's real window on every operating system and waits for it to be drawn.
- `taxilane doctor` runs on every operating system, and any failed check fails the job.
- The hooks run as they are written in Claude Code's settings, and the states "needs you" and "done" must reach Herdr. Windows gets a stand-in `herdr.exe`, so it also checks that the background command finishes its work.
- `taxilane uninstall --yes` runs after installing from each installer and must leave nothing behind.
- The Cask job reads the whole list of Homebrew's commands before looking for `trust`, and `shellcheck` checks every script in `.github/`.
- On Windows the app also writes a `taxilane` shell script next to `taxilane.cmd`. The new hooks' check showed that Claude Code's hooks never ran there: Claude Code runs them in Git Bash, which doesn't find a `.cmd` by its bare name. An install without that script reads as broken, and "Repair" writes it.
- The release build keeps the command line's entry point. The same check then showed that no background command had ever run in the Windows release, so Herdr never got an agent's state from it.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `packaged-smoke-test`: new requirements for the window, the installation check, the installed hooks, the uninstall and the scripts' static analysis.
- `command-line-tool-setup`: the Windows launcher also works in Git Bash, and an incomplete one is broken.
- `installation-check`: an incomplete launcher fails the check.
- `claude-code-hooks`: the notice also suggests repairing a broken command when the hooks are installed.

## Impact

- `desktopApp`: a window check that only runs when its variable is set, in `smoke/`, with a dispatch line in `main.kt`.
- `core`: `CommandLineTool`, and the texts of the broken state in every language.
- `desktopApp/proguard-rules.pro`: the entry point background commands start with.
- `.github/smoke/`: the macOS, Linux, Windows and Homebrew scripts, and new shared checks.
- `.github/workflows/test-suite.yml`: `shellcheck` in the `Static analysis` job.
- `docs/process/release.md` and its Spanish translation.
- Closes #463.

## Non-goals

- Judging looks or wording, or comparing screenshots.
- Starting the tour's agent or a real Claude Code, which needs an account.
- The old `shogun` launcher, whose names stop working on 2027-01-10.
- Notifications sent while the app is closed and the sync of Orca's board: they start through the same launcher the hooks' check already exercises.
