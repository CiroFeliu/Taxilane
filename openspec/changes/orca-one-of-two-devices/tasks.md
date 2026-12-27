# Tasks

## 1. Check Orca by hand

- [ ] 1.1 Ask the user for permission with the exact Orca commands and the ones that undo them, then check on Orca 1.4.324, in a throwaway repository: an emulator shown over a booted simulator, the simulator shown over an emulator, and the simulator shown over a phone. The replaced device keeps running in the three. If one doesn't, stop and update the design

## 2. Core

- [ ] 2.1 Move the version comparison from `CliOrcaClient` to the domain, with its tests, and add to `OrcaStatus` whether the running Orca leaves a replaced simulator booted: tests for 1.4.304, 1.4.305, a newer one and no version, seen failing first
- [ ] 2.2 `ShowEmulatorInOrcaUseCase`: tests for a device started beside the other one on Orca 1.4.305 (shown, the lookup not run) and on 1.4.304 (skipped), seen failing, then use the status
- [ ] 2.3 `OpenWorktreeInOrcaUseCase`: tests for the simulator beside a phone, beside an emulator and beside both on Orca 1.4.305 (phone, emulator and phone shown, `devicesSkipped` false), on 1.4.304 and with a failing status (neither), and that the status isn't read with one device, seen failing, then apply the order
- [ ] 2.4 `OpenGroupInOrcaUseCaseTest`: a member with a phone and a booted simulator on both versions

## 3. Command line

- [ ] 3.1 Tests for `emulator start`, `simulator start`, `device acquire` and `open --orca` (a worktree and a group) on both versions, seen failing: shown and `"orcaView": "shown"` on 1.4.305, skipped with the new reason on 1.4.304
- [ ] 3.2 Move the reasons of a skipped start and acquisition to a file of their own with the new texts, built from the domain's constant; lower `TaxilaneCli.kt`'s cap if it ends more than 10 lines under it

## 4. Desktop app

- [ ] 4.1 The reason in English and Spanish, with the tests of the three surfaces of #542 updated and seen failing first
- [ ] 4.2 `OrcaWiringTest` and the emulator's start: shown on 1.4.305 beside the other device, skipped on 1.4.304

## 5. Documentation

- [ ] 5.1 Update `docs/agents.md` and `docs/guide/cli.md` (`open`, `emulator`, `simulator`, `device` and the JSON table) with their Spanish translations, and `docs/architecture/` where it describes the rule; `mkdocs build --strict` passes

## 6. Verification

- [ ] 6.1 `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass, through `taxilane build run`
- [ ] 6.2 With the built command line and the user's permission, on Orca 1.4.324: `open --orca`, `emulator start` and `simulator start` in a worktree with two devices show the expected one and say so

## Workflow follow-up

- `code-review high` on the uncommitted change, fixing what holds up.
- Archive the change. In both roadmaps, the entry about a worktree with its emulator and its simulator keeps its first line and replaces the two below it: Orca 1.4.324 shows one device per worktree, and Taxilane shows one of the two from Orca 1.4.305. Then the implementation commit and push, the update with `develop` and the pull request to `develop` with `Closes #555`.
