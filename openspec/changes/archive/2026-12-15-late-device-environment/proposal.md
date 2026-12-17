# Proposal

## Why

A Claude Code session only gets the worktree's environment once, when it starts: `taxilane hook session-start` appends a snapshot of `export` lines to `$CLAUDE_ENV_FILE`. Devices are acquired on demand, usually after the session started (`taxilane emulator start`, `taxilane simulator start`, a `--wait` that is served minutes later, `taxilane device acquire`, a custom pool slot), so the session never sees `ANDROID_SERIAL` or `IOS_SIMULATOR_UDID` and `adb`, Gradle, `flutter -d "$ANDROID_SERIAL"` or `xcodebuild -destination "id=$IOS_SIMULATOR_UDID"` target another device or none. The opposite happens too: a session keeps the serial of a device the pool released and gave to another worktree.

## What Changes

- The session start hook keeps the variables that depend on an acquisition (the emulator's `ANDROID_SERIAL`, the simulator's `IOS_SIMULATOR_UDID`, the physical device variables with their legacy `SHOGUN_*` copies, and custom pool slot variables) current for the whole session: every shell command the agent runs sees the device the worktree holds at that moment, and none once it is released.
- This also happens when the worktree has no environment yet at session start but its repository declares a device provider or a custom pool, which today writes nothing.
- A new internal command, `taxilane hook session-env <worktree>`, refreshes the worktree's live device variables; the session runs it only when the worktree's reservations or the machine's device leases changed since the last refresh.
- Declared variables of `env` keep their precedence, and the legacy `SHOGUN_*` device variables keep being delivered as they are today.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `command-line-tool`: the `SessionStart` hook delivers device variables that stay current for the session, also in worktrees with no environment at session start; new `taxilane hook session-env`.
- `device-capacity-wait`: a session whose start waited for capacity sees the device's variable in its next commands.

## Impact

- `cli`: `hookSessionStart`, a new hook subcommand, its help line.
- `core`: which variable names depend on an acquisition, the live file's content and location in the worktree's Git administrative directory.
- Docs: the agent integration page and the CLI guide (English and Spanish).
- No change for agents other than Claude Code, nor for `taxilane env`, Herdr or the environment file.
