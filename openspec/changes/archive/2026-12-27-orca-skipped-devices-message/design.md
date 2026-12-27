# Design

## Context

See proposal.md for the motivation. `OpenWorktreeInOrcaUseCase` sets `devicesSkipped` when the simulator is booted and there is also a running emulator or a held physical device. The flag reaches both surfaces, and the app drops it in three places:

| Opening | Where it's lost |
|---|---|
| "Open in Orca" | `ProjectWorktrees.openInOrca` keeps only the outcome in `WorktreeSuccess.OpenedInOrca` |
| "Open all in Orca" | `GroupOpenings` keeps only alias and outcome in `MultirepoNotice.GroupOpened` |
| "New change" | the dialog's label for an opening reads only its outcome |

Focusing an agent's own pane and opening the multirepo agent never look up devices, so they have nothing to say.

`TaxilaneCli.kt` is 2 lines under its cap. #543 changes `OpenGroupInOrcaUseCase` at the same time to look up each member's held device.

## Goals / Non-Goals

**Goals:**
- Texts that are true for every combination that sets the flag, for a worktree and for a group, before and after #543.

**Non-Goals:**
- Which devices are shown when opening, `devicesSkipped` in the JSON, and the message of `emulator start`.
- The held device of a group's members (#543).

## Decisions

- **One text that covers both cases, instead of naming the exact device.** The simulator is always one of the two, so the text says the simulator is booted while an emulator runs or a physical device is held. Alternative: replace the flag with the list of skipped devices. It would name the device, but it changes the model #543 is touching and would leave the JSON's boolean as a second source for the same fact.
- **The text says what Taxilane did, not what Orca shows.** Orca's view may still show the simulator from an earlier start, so "no device is shown" could be false.
- **The reason is that Orca shows one device per worktree**, not that it would shut the simulator down. Orca 1.4.243 did shut it down. Orca 1.4.324, checked on macOS with a physical device over USB, replaced the simulator in the view and left it booted, 3 times out of 3. The text has to be true on both. Whether to show one of the two on newer versions is #555; until then showing none stays, since it is safe on every version. The message when a device is acquired gave the same outdated reason and changes too.
- **Command line**: `skippedDevicesLine(path, opening)` in `RunnerOpeningLines.kt` returns the line or `null`, and escapes invisible characters in the path like `openingLine`. `TaxilaneCli.kt` keeps only the two dispatch lines.
- **App**: `WorktreeSuccess.OpenedInOrca` gets `devicesSkipped` and `MultirepoNotice.GroupOpened` gets the aliases without devices, both **without a default value**. The texts are joined to today's with " · ", as other success messages do. Alternative: a separate warning notice that stays until dismissed. Nothing failed and nothing needs doing, so it would weigh more than the fact deserves.
- **Long messages stay 8 seconds**, decided by length in `AppMessages`. The new text has about 200 characters, too many for 4 seconds. Alternative: each caller passes its duration. Every caller would have to know its text's length in each language.
- **A started simulator is skipped while a phone is held** (added after the first review). `simulator start` and the app's start only looked for a running emulator, so the simulator replaced the phone in Orca's view, while opening the same worktree showed neither. Both now ask `HasDeviceBesideSimulatorUseCase`, wired once in the engine. A failing lookup counts as no device and doesn't stop the other one. Starting an emulator while a phone is held still shows the emulator: nothing is shut down, and it was started on purpose.
- **The app's simulator start moves from `AppContainer` to `OrcaWiring.kt`**, where a test can reach it.

## Barrier

The bug is a field of the opening that a surface ignored. No general test can say which fields a surface must show, so the barrier is the missing default: whoever builds either message has to say whether devices were skipped, or the code doesn't compile. Tests cover each surface in both languages.

## Risks / Trade-offs

- [The text doesn't say which of the two devices was the other one] → the worktree's detail shows its running emulator and its held device.
- [The new duration also affects other long messages, such as a cleanup's summary] → they stay longer, never shorter, and a new message still replaces the one shown.
- [#543 merges first or second] → no shared production file; whoever merges second runs the whole suite.
- [How the message reads with the real Orca is not covered by tests] → checked by hand on Orca 1.4.324 with a held phone and the simulator booted, before the reason changed: `open --orca`, `simulator start` and the app's "Open in Orca" said it, and Orca's view kept the phone. Not checked by hand: groups, "New change", the app's simulator start, and an Android emulator instead of the phone.
