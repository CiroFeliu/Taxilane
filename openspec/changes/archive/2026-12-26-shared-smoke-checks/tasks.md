# Tasks

## 1. Test of the shared checks

- [x] 1.1 Write `.github/tests/smoke-checks-test.sh` with a `HOME` of its own and a stand-in `taxilane`, and see it fail with today's scripts for `BACKGROUND_TASK`, for rules on standard error and for the checks Windows doesn't run
- [x] 1.2 Run it in the `Tests` jobs of Linux, macOS and Windows from `test-suite.yml`

## 2. Shared checks

- [x] 2.1 Split `check-window.sh` into `open-window.sh` and the shared `check-window.sh`
- [x] 2.2 Move the stand-in `herdr` to `prepare-herdr.sh`, and make `check-hooks.sh` take the `PATH` from its caller, read the rules from standard output only and fail on `BACKGROUND_TASK`
- [x] 2.3 Split `check-uninstall.sh` into `run-uninstall.sh` and the shared `check-items.sh`
- [x] 2.4 Update `smoke-macos.sh` and `smoke-linux.sh`
- [x] 2.5 Verify `smoke-checks-test.sh` and `shellcheck` pass

## 3. Windows

- [x] 3.1 Run `check-doctor.sh`, `check-window.sh`, `check-hooks.sh` and `check-items.sh` from `smoke-windows.ps1` and delete its own versions

## 4. Docs and integration

- [x] 4.1 Update the packaged smoke test section of `docs/process/release.md` and `release.es.md`; verify with `mkdocs build --strict`
- [x] 4.2 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`
- [x] 4.3 With the maintainer's approval, run `Release candidate` by hand on the branch and verify the smoke jobs with `smoke-verdict.sh`: all passed except the Homebrew Cask on Apple Silicon, which this change doesn't touch and GitHub gave no runner
