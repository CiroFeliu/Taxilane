# Tasks

## 1. Launcher

- [ ] 1.1 Add tests that fail on today's code: with an app launcher the background command is that launcher plus the arguments, and starting a missing executable doesn't throw and records one redacted `BACKGROUND_TASK` entry without the session; run them and see them fail
- [ ] 1.2 Add `SelfCommandLauncher` in `core`'s infrastructure, delegate to it from `HostNotificationSetup`, and move the existing command tests to it; `./gradlew :core:test` passes
- [ ] 1.3 Add a CLI test that `hook session-start` in a Herdr pane still delivers the environment and the rules when the background command can't start; it passes
- [ ] 1.4 Update `docs/architecture/notifications.md` and `.es.md` (how the background command starts, where a failed start goes); `mkdocs build --strict` passes

## 2. Packaged check

- [ ] 2.1 Add `.github/smoke/check-background-command.sh` and call it from `smoke-macos.sh` and `smoke-linux.sh`; run against the local packaged app in an isolated home, it fails on the build from before the fix and passes on the one after
- [ ] 2.2 Add the Windows check to `smoke-windows.ps1`; it passes in the workflow run of 3.2
- [ ] 2.3 Describe the check in `docs/process/release.md` and `.es.md`; `mkdocs build --strict` passes

## 3. Verification

- [ ] 3.1 `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass
- [ ] 3.2 Start the `Release candidate` workflow by hand on the pushed branch; the smoke test passes on macOS, Linux and Windows

## Workflow follow-up

- `code-review high` on the uncommitted change, fixing what holds up.
- Archive with `/openspec-archive-change`, then the implementation commit and push, 3.2, the update with `develop`, the pull request to `develop` with `Closes #443`, and the issue to In review.
