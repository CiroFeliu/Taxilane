# Design

## Context

See proposal.md for the motivation. The rule lives in two places in `core`:

| Action | Where it's decided |
|---|---|
| `emulator start`, `simulator start`, `device acquire`, and the app's starts | `ShowEmulatorInOrcaUseCase` returns `Skipped` when the caller's lookup finds the other device |
| Opening a worktree or a group | `OpenWorktreeInOrcaUseCase.showRunningDevice` sets `devicesSkipped` when the simulator is booted beside an emulator or a held phone |

What is known about Orca, and where from:

| Fact | Source |
|---|---|
| Orca 1.4.243 shut down the simulator when another device was shown in its worktree | seen by hand (#542) |
| Orca 1.4.324 on macOS left the simulator booted when a phone over USB replaced it, 3 of 3 tries, with and without `--focus` | seen by hand (#542) |
| Until 1.4.304 the switch always shut the replaced simulator down. From 1.4.305 it only shuts down a simulator Orca booted itself | Orca's public source: commit `47b1065208`, "don't shut down a user-booted iOS simulator when attaching another", first released in `v1.4.305` (`v1.4.304` doesn't contain it) |
| Orca 1.4.324 on macOS left a simulator booted with `simctl` running when an Android emulator replaced it, and left the emulator running when the simulator replaced it, 3 of 3 tries each way, with and without `--focus`, also a minute later | seen by hand for this change, in a throwaway worktree |
| The switch is the same code whatever device replaces the simulator, emulator or phone, and never shuts down an Android device | read in the source of 1.4.324 (`stopActiveForSwitch`). The simulator shown over a held phone wasn't checked by hand |
| Orca keeps one active device per worktree, so it can't show two at once. `emulator.tabs.v1` is about listing and closing the worktree's emulator tab | read in the same source (`activeByWorktree`) and in `orca emulator tabs --help` |
| No capability in `orca status` announces the fix | the commit adds none; `emulator.shutdown-active-device.v1` predates it or is unrelated, its meaning wasn't established |

Taxilane boots the worktree's simulator with `simctl` before it asks Orca to show it, so Orca finds it booted and doesn't count it as its own.

`TaxilaneCli.kt` is 7 lines under its cap.

## Goals / Non-Goals

**Goals:**
- On Orca 1.4.305 or newer, one device shown instead of none, in every action that shows a device.
- On older versions, the same behaviour as today with a reason that is true for them.

**Non-Goals:**
- Showing two devices of one worktree at once: Orca can't.
- Keeping, when opening, the device Orca's view already shows instead of choosing by kind (see Decisions).
- Raising Orca's minimum version.
- The fields of the JSON: `devicesSkipped` and `orcaView: skipped` stay, and are only set on older versions.

## Decisions

- **The Orca that leaves the simulator booted is told by its version, 1.4.305 or newer.** `orca status` already gives `appVersion` and Taxilane already compares it with the minimum. Alternative: a capability from `orca status`. None announces the fix, so there is nothing to read. Alternative: raise the minimum version to 1.4.305 and delete the rule. It is less code, but every Orca feature would stop working for whoever runs an older one, for a case few worktrees are in.
- **A version that can't be read counts as older.** Showing neither is safe on every version.
- **A started or acquired device is the one shown.** The user or the agent just asked for it. This also ends the exception of #542, where a started simulator left the held phone in the view: that was chosen so a start and an open agreed while both showed none.
- **Opening shows the held physical device, else the running emulator, else the booted simulator.** It extends the order opening already has (the phone in place of the emulator), and needs nothing new from Orca. Alternative: read which device Orca's view shows (`orca emulator list`) and keep it. It avoids switching the view on an open, but adds an Orca read to every open with two devices, and Orca forgets the active device when it restarts, so the order by kind would be needed anyway. Left out; it can be added later without changing this rule's default.
- **`OrcaStatus` answers the question**, with a property derived from its version and one constant for 1.4.305 in the domain. The comparison of versions moves from `CliOrcaClient` to the domain, so the minimum version and this threshold use the same one.
- **`ShowEmulatorInOrcaUseCase` uses the status it already reads**: on a newer Orca it doesn't run the caller's lookup at all. No caller changes.
- **`OpenWorktreeInOrcaUseCase` reads the status only when the simulator is booted beside another device.** One more Orca call in that case, none in the others. A failing read counts as older. Alternative: have the launcher return the status it reads when it checks Orca is running. It saves the call but changes the launcher's interface for every runner action.
- **`HasDeviceBesideSimulatorUseCase`, `devicesSkipped` and `OrcaEmulatorView.Skipped` stay** for older versions. They can go when the minimum version passes 1.4.305.
- **The reason on older versions names the version**: the installed Orca would shut the simulator down, and 1.4.305 or newer shows one of the two. The texts take the number from the domain's constant. They stay true without knowing the exact version, so `RunnerOpening` doesn't carry it.
- **Command line texts**: the reasons of a skipped start and a skipped acquisition move from `TaxilaneCli.kt` to a file of their own, next to `skippedDevicesLine`. `TaxilaneCli.kt` keeps the dispatch lines, and its cap is lowered if it ends more than 10 lines under it.

## Risks / Trade-offs

- [What Orca does when the simulator replaces a held phone is only read in its source] → no phone was connected for the hand check; the emulator, which the same code handles, kept running.
- [A simulator Orca booted itself is still shut down when replaced, on every version: for example one the user boots from Orca's device picker after Taxilane stopped it. This also happens when opening the worktree, where nobody asked to change the device; the code review raised it] → accepted: Taxilane can't tell who booted a simulator, `taxilane simulator start` boots it again, and the documentation says so.
- [A pre-release of 1.4.305 without the fix would count as newer] → Orca's releases around it aren't pre-releases.
- [Opening a worktree switches Orca's view to the phone or the emulator when it was showing the simulator from a start] → the other device keeps running and the start shows it again; see the alternative left out.
- [Orca changes the behaviour again in a later version] → the hand check is repeated when the roadmap's Orca checks are, and the threshold is one constant.
