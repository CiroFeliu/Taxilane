# Proposal

Issue: #555.

## Why

A worktree whose iOS simulator is booted, and which also has an Android emulator running or holds a connected Android physical device, gets neither device shown in Orca's emulator view. The rule protects the simulator: Orca shows one device per worktree, and Orca 1.4.243 shut down the simulator it was showing when another device took its place.

Orca 1.4.305 and newer no longer do that with a simulator they didn't boot, and Taxilane always boots the worktree's simulator itself. So on those versions Taxilane hides both devices for a reason that no longer applies.

## What Changes

With Orca 1.4.305 or newer:

- Starting the worktree's emulator shows it in Orca even when its simulator is booted.
- Starting the worktree's simulator shows it even when its emulator runs or it holds an Android physical device.
- Acquiring an Android physical device shows it even when the simulator is booted.
- Opening a worktree, alone or as a member of a group, from the command line or the desktop app, shows one of its devices: the held physical device, else the running emulator, else the booted simulator.
- The device that isn't shown keeps running. No message about skipped devices is given, `devicesSkipped` is `false` and `orcaView` is `shown`.

With an Orca older than 1.4.305, or one whose version can't be read:

- Nothing changes in what is shown: neither device, as today.
- The messages of the command line and the desktop app give the reason that applies to that version, and say that Orca 1.4.305 or newer shows one of the two.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `orca-integration`: which device is shown when a worktree has its simulator and another device, by Orca version, when starting a device, acquiring one and opening a worktree or a group; and what the messages say on the versions that still show neither.

## Impact

- `core`: `OrcaStatus` says whether the running Orca leaves a replaced simulator booted; `ShowEmulatorInOrcaUseCase` and `OpenWorktreeInOrcaUseCase` ask it before skipping. The version comparison moves from `CliOrcaClient` to the domain.
- `cli`: the texts for a skipped device, moved out of `TaxilaneCli.kt`.
- `desktopApp`: the reason in the English and Spanish texts.
- Documentation in `docs/`, English and Spanish, and the roadmap entry. No new dependencies, and no change in the JSON's fields.
