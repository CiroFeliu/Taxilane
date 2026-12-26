# Design

## Context

See proposal.md for the motivation. Two paths attach devices, and both are affected:

- `ShowEmulatorInOrcaUseCase`, called by `simulator start`, `emulator start`, `device acquire` and the desktop app's starts, returns `Shown` whenever `attachEmulator` doesn't fail.
- `OpenWorktreeInOrcaUseCase`, called by `open --orca`, groups and the desktop app, has its own attach. When it takes the focus, it attaches before the agent's terminal exists. With `--no-focus` it already attaches afterwards (#524).

What is known about Orca 1.4.243, from issue #535 and the archived `orca-herdr-app-no-focus` design:

- `emulator attach` answers `"attached": true` whether or not a tab was added.
- The emulator's tab is only added when the worktree already has a tab group. Attaching again once it has a terminal adds it.
- An attach without `--focus` adds the tab in the background. The archived `orca-emulator-attach` design observed that nothing visible happened without `--focus`, so this was read again in Orca's source at `v1.4.243`: every attach sends the renderer the event that adds the tab when the worktree has a group and hands the new stream to a tab already there, and `--focus` only sends a second event that brings the tab to the front.

`orca terminal list --worktree` is already parsed by `OrcaClient.terminals`. Nothing Taxilane reads lists the other kinds of tab (editor, emulator).

## Goals / Non-Goals

**Goals:**
- Never claim that a device is shown when nothing indicates it can be.

**Non-Goals:**
- Creating a terminal or a tab in Orca so that the device can be shown after a start.
- Reporting in the desktop app whether a started device was shown.
- Changing `open --no-focus`, which attaches nothing when it finds a live agent.

## Decisions

### A worktree without terminals gives `NoTerminals`

`ShowEmulatorInOrcaUseCase` reads the worktree's terminals, attaches the device with the focus as today, and returns `OrcaEmulatorView.NoTerminals` when the list was empty, `Shown` otherwise. A failure to list them gives `Failed`, like any other Orca error, but only after attaching the device: the list is only used for the report.

The terminals are read before attaching: attaching a simulator that has just booted takes about 12 seconds, and a terminal opened meanwhile would give a false `shown`.

- Discarded: not attaching without terminals. A worktree can hold only an emulator or editor tab, and starting its device again must show it live.
- Discarded: `liveTerminalCount` of `worktree ps`. It saves a command, but needs a new field in the model and counts a tab whose terminal has ended as none.
- Discarded: attaching again until the tab appears. Orca's answer doesn't tell, so there is nothing to wait for.

### The note doesn't claim either way

Having no terminals is a proxy for having no tabs, so the note says that the device *may not be* in the emulator view, and to open a terminal there and run the command again. The three commands share the text, in a file of its own because `TaxilaneCli.kt` is at its length cap.

### Opening always attaches after the terminal, without the focus

`OpenWorktreeInOrcaUseCase` uses the live agent or starts a new one first, and then attaches the device with `focus = false`, whatever the launcher does with the focus. Attaching with the focus at that point would put the emulator's tab in front of the agent's.

- Discarded: attaching before and again after. It costs two attaches, and the first one can shut down a simulator shown in the view for nothing.

### Barrier

Tests of `OpenWorktreeInOrcaUseCase` check that the attach comes after the terminal's event and that no path of an open asks for the focus for a device. Tests of the three commands check that they don't say "shown" without terminals. No architecture rule applies: the fault was trusting an external answer, which no static check can see.

## Risks / Trade-offs

- [The behaviour in the real Orca after a *focused* terminal or a live agent is read in its source, not checked by running it, also when the view already shows another device or a frozen frame] → Manual check by the maintainer before merging, listed in tasks.md. Agents don't run Orca commands that write.
- [A worktree with only editor or emulator tabs gives `no-terminals` although the device is shown] → The note says "may not be".
- [A terminal that Orca lists without a tab would still give `shown`] → `terminal list` has an `orphaned` flag, never seen true in the fixtures. Accepted.
- [If the agent doesn't start, `open` no longer attaches the device] → The open fails anyway, and `--no-focus` already works so.
- [One more Orca command per start] → It runs inside the existing 30-second limit.
