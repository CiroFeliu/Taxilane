# Proposal

## Why

Claude Code runs its hooks on Windows in Git Bash, which needs the `taxilane` shell script the app now writes next to `taxilane.cmd`. Whoever updates the `.msi` from 1.4.1 doesn't have it, so their hooks keep failing until they press "Repair". The notice that offers it almost never shows on Windows: it waits for a Claude agent without a known state, and there agents come from Herdr or Orca, which report one. It also stays hidden for anyone who once dismissed the suggestion to install the hooks. `taxilane doctor` and the app's installation check do fail, but say the launcher no longer exists when it exists and is incomplete.

## What Changes

- The app offers to repair the command whenever its hooks are in the user settings and the command can't run them, whatever agents are detected.
- That notice has its own text and its own dismissal, which lasts until the command works again. The suggestion to install the hooks keeps its conditions.
- An incomplete command is told apart from one whose app is gone in `taxilane doctor`, the installation check window and Preferences.
- The Windows smoke test puts back what 1.4.1 left, starts the app, expects the repair to be suggested, repairs and runs the hooks.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `claude-code-hooks`: when the repair is suggested and how it is dismissed.
- `command-line-tool-setup`: an incomplete launcher reads as incomplete.
- `installation-check`: the reason given for a command that can't run.
- `packaged-smoke-test`: a check of an updated Windows install.

## Impact

`CommandLineTool`, the installation report's texts, `ClaudeHooksState` and its notice, one new field in `~/.taxilane/settings.json`, the smoke-test mode's report and `smoke-windows.ps1`. The JSON of the command line doesn't change.

## Non-goals

- Detecting agent processes on Windows.
- Repairing without asking.
