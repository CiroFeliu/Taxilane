## 1. Core

- [ ] 1.1 Write failing tests for `DeleteUnusedSwiftBuildsUseCase` and `TrimDerivedDataUseCase` with a detection that ran out of time, with and without something to delete.
- [ ] 1.2 Make both receive the `AgentDetection` and fail with `RunningAgentsUnchecked`; verify the tests of 1.1 and the existing ones pass.
- [ ] 1.3 Add the architecture rule for the detector's construction, seen failing on the two call sites of `TaxilaneCli.kt`.

## 2. Command line

- [ ] 2.1 Write failing tests: a scan that runs out of time with `remove`, `xcode clean --swift-build` and `xcode trim`, with and without a runner reporting agents, and a scan that fails for another reason.
- [ ] 2.2 Use the engine's detection in the three commands, with the check outside `TaxilaneCli.kt`; verify the tests of 2.1 and the rule of 1.3 pass.

## 3. Desktop app

- [ ] 3.1 Write failing tests for a failed scan right before the cleanup and in an earlier periodic check, with and without a runner reporting agents.
- [ ] 3.2 Keep the agents of the last scan that worked for the cleanup, stop when the scan runs out of time and show the notice; verify the tests of 3.1 pass.
- [ ] 3.3 Pass the detection to the quota and to "Delete unused .build".

## 4. Document and validate

- [ ] 4.1 Update the guide and the architecture page in both languages; verify with `mkdocs build --strict`.
- [ ] 4.2 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`; all pass.

## Workflow follow-up

- `code-review high` on the uncommitted change, fix what holds up, re-run the tests.
- Archive the change, then commit and push.
- Update with `develop`, then open the pull request against `develop` with `Closes #473` and `Closes #459`, assigned to CiroFeliu, and move both to In review.
