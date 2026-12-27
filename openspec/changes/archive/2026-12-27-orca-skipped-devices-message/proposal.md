# Proposal

Issue: #542.

## Why

A worktree whose iOS simulator is booted, and which also has an Android emulator running or holds a connected Android physical device, opens in Orca with no device shown. That is on purpose, because Orca would shut the simulator down, but the user isn't told properly: the desktop app says nothing, and the command line blames "its emulator and simulator" even when the other device is a held phone.

## What Changes

- After "Open in Orca", the app's message also says that its devices weren't shown and why.
- After "Open all in Orca", the message names the repositories whose devices weren't shown, and why.
- "New change", when it opens the worktrees in Orca, says it next to each repository it happened in.
- The command line's message covers a held physical device as well as an emulator, for one worktree and for a group.
- The app's messages of more than 100 characters stay 8 seconds instead of 4, so the reason can be read.
- An opening without skipped devices keeps today's messages. Which devices are shown, and the JSON, don't change.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `orca-integration`: a new requirement to say, from the command line and the desktop app, why an open showed no device, also when the other device is a held physical one.
- `ui-consistency`: how long a success message stays on screen.

## Impact

- `cli`: the message moves from `TaxilaneCli.kt` to `RunnerOpeningLines.kt`.
- `desktopApp`: the success and multirepo notices, the "New change" dialog, `AppMessages` and the texts in both languages.
- `core`: no change.
- Documentation in `docs/`, English and Spanish. No new dependencies.
