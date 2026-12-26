# Tasks

## 1. Starting or acquiring a device

- [x] 1.1 Add `OrcaEmulatorView.NoTerminals` and return it from `ShowEmulatorInOrcaUseCase` when Orca lists no terminal in the worktree, attaching the device anyway. Tests written first and seen failing: no terminals, terminals that can't be listed; the existing `Shown` cases get a terminal
- [x] 1.2 Print the shared note in `simulator start`, `emulator start` and `device acquire`, and report `"orcaView": "no-terminals"`. Tests of the three commands written first and seen failing: the note, the JSON value, no "shown" and exit code 0
- [x] 1.3 Update `docs/guide/cli.md` (JSON table included), `docs/agents.md` and `docs/architecture/domain.md` with the new outcome, and their Spanish translations; `mkdocs build --strict` passes

## 2. Opening a worktree

- [x] 2.1 Attach the device after the agent's terminal is started or focused, never with the focus, in `OpenWorktreeInOrcaUseCase`. Tests written first and seen failing: new terminal, live agent, emulator, simulator and physical device, and no request for the focus; the `--no-focus` tests pass unchanged
- [x] 2.2 Update the order in the CLI's tests of `open --orca`, and in `docs/guide/cli.md` and `docs/architecture/domain.md` with their Spanish translations; the tests and `mkdocs build --strict` pass

## 3. Verification

- [x] 3.1 `./gradlew test koverVerify detekt detektBaselineCheck :cli:e2eTest` and the ratchet against `origin/develop` pass, with no length cap changed

## Workflow follow-up

- `code-review high` on the uncommitted change, fixing what holds up.
- Archive with `/openspec-archive-change`, then the implementation commit and push, the update with `develop` and the pull request to `develop` with `Closes #535`.
- Before merging, the maintainer checks in the real Orca:
  - `taxilane simulator start --json` in a worktree without tabs reports `no-terminals` and the note; after opening a terminal there, it reports `shown` and the tab is there.
  - `taxilane open <id> --orca` in a worktree without tabs whose simulator is booted: the emulator's tab is there and the agent's terminal is in front.
  - The same with a live agent, with the view already showing another device, and with a tab frozen because the emulator was restarted outside Taxilane.
