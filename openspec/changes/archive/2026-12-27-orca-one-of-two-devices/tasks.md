# Tasks

## 1. Check Orca by hand

- [x] 1.1 With the user's permission, check on Orca 1.4.324, in a throwaway worktree: an emulator shown over a booted simulator and the simulator shown over an emulator. The replaced device keeps running in both. The simulator over a phone wasn't checked: no phone was connected

## 2. Core

- [x] 2.1 Move the version comparison from `CliOrcaClient` to the domain, with its tests, and add to `OrcaStatus` whether the running Orca leaves a replaced simulator booted: tests for 1.4.304, 1.4.305, a newer one and no version, seen failing first
- [x] 2.2 `ShowEmulatorInOrcaUseCase`: tests for a device started beside the other one on Orca 1.4.305 (shown, the lookup not run) and on 1.4.304 (skipped), seen failing, then use the status
- [x] 2.3 `OpenWorktreeInOrcaUseCase`: tests for the simulator beside a phone, beside an emulator and beside both on Orca 1.4.305 (phone, emulator and phone shown, `devicesSkipped` false), on 1.4.304 and with a failing status (neither), and that the status isn't read with one device, seen failing, then apply the order
- [x] 2.4 `OpenGroupInOrcaUseCaseTest`: a member with a phone and a booted simulator on both versions

## 3. Command line

- [x] 3.1 Tests for `emulator start`, `simulator start`, `device acquire` and `open --orca` (a worktree and a group) on both versions, seen failing: shown and `"orcaView": "shown"` on 1.4.305, skipped with the new reason on 1.4.304
- [x] 3.2 Move the reasons of a skipped start and acquisition to a file of their own with the new texts, built from the domain's constant; lower `TaxilaneCli.kt`'s cap if it ends more than 10 lines under it

## 4. Desktop app

- [x] 4.1 The reason in English and Spanish, with the tests of the three surfaces of #542 updated and seen failing first
- [x] 4.2 `OrcaWiringTest`: a simulator started from the app is shown on 1.4.305 beside a held phone and skipped on an older Orca; the emulator's start goes through the same use case, covered in `core`

## 5. Documentation

- [x] 5.1 Update `docs/agents.md` and `docs/guide/cli.md` (`open`, `emulator`, `simulator`, `device` and the JSON table) with their Spanish translations, and `docs/architecture/` where it describes the rule; `mkdocs build --strict` passes

## 6. Verification

- [x] 6.1 `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass, through `taxilane build run`
- Not done: running the built command line against Orca 1.4.324 with two devices. It needs a throwaway repository with both providers and devices taken from the machine's real pools; what Orca does was checked by hand in 1.1 and what Taxilane asks of it is covered by tests

## Workflow follow-up

- `code-review high` on the uncommitted change, fixing what holds up.
- Archive the change. In both roadmaps, the entry about a worktree with its emulator and its simulator keeps its first line and replaces the two below it: Orca 1.4.324 shows one device per worktree, and Taxilane shows one of the two from Orca 1.4.305. Then the implementation commit and push, the update with `develop` and the pull request to `develop` with `Closes #555`.
