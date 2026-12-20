## 1. Tell a failed scan apart in core

- [ ] 1.1 Write failing tests in `core` for a failed scan (`ps` and `lsof`) between two that work, with and without a runner reporting agents, for the session records it must keep, and for a stale record still discarded after a scan that works; verify they fail before the fix.
- [ ] 1.2 Add `detect(searches, last)` and `AgentDetection` to `DetectRunningAgentsUseCase`, with `invoke` built on it, and keep session records when the scan fails; verify the tests of 1.1 and the existing detection tests pass.
- [ ] 1.3 Make `ClaudeBackgroundShells` tell an unreadable listing from no shells, and reuse the last known shells in `detect`; verify with a test of an agent in background during a failed scan.

## 2. Keep the last known agents in the watch

- [ ] 2.1 Write failing tests in `cli` for each scenario of the watch's new requirement, with the failed check between two that work; verify they fail before the fix.
- [ ] 2.2 Return the detection from `RepositoryStatusReader.detectAgents` and keep the last known processes between checks in `StatusWatchCommand`; verify the tests of 2.1 and the existing status tests pass.
- [ ] 2.3 Describe it in the `status --watch` section of `docs/guide/cli.md` and `docs/guide/cli.es.md`; verify with `mkdocs build --strict`.

## 3. Don't clean up without knowing the agents

- [ ] 3.1 Write failing tests in `cli` for `clean` in a repository and in a multirepo folder: a scan that runs out of time, and one that can't be done while a runner reports an agent; verify they fail before the fix.
- [ ] 3.2 Make `ReadGroupsUseCase` return the detection with the groups, and make `clean` stop or warn from it in both places, with the check in a file of its own; verify the tests of 3.1 and the existing cleanup tests pass.
- [ ] 3.3 Describe it in the `clean` section of `docs/guide/cli.md` and `docs/guide/cli.es.md`; verify with `mkdocs build --strict`.

## 4. Validate

- [ ] 4.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`; all pass.
- [ ] 4.2 Run the built CLI's watch with a `ps` first in its `PATH` that fails on demand; no line is printed while it fails.

## Workflow follow-up

- `code-review high` on the uncommitted change, fix what holds up, re-run the tests.
- Archive the change, updating the roadmap if it mentions this, then commit and push.
- Update with `develop`, then open the pull request against `develop` with `Closes #447`, assigned to CiroFeliu, and move #447 to In review.
