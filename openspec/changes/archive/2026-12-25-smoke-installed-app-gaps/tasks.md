# Tasks

## 1. Window of the installed app

- [x] 1.1 Add the window check to `desktopApp`'s `smoke/`, tests first, moving code out of `main.kt` to stay under its cap
- [x] 1.2 Open the window from the macOS, Linux and Windows scripts and check the version, the exit and the diagnostics log
- [x] 1.3 Verify the check fails on an app made to fail when opening its window

## 2. Installation check and hooks

- [x] 2.1 Run `taxilane doctor --json` on every operating system and fail on any failed check
- [x] 2.2 Run the hooks from `settings.json` on macOS and Linux, and check "needs you" and "done" reach the stand-in `herdr`
- [x] 2.3 Do the same on Windows with a compiled stand-in `herdr.exe`
- [x] 2.4 Write a `taxilane` shell script next to `taxilane.cmd`, tests first, remove both together and read an install without it as broken
- [x] 2.5 Keep the entry point of background commands in the release build
- [x] 2.6 Run `taxilane --version` in Git Bash in the Scoop job
- [x] 2.7 Suggest repairing the command when the hooks are installed and it is broken, tests first
- [x] 2.8 Leave a `taxilane.cmd` the user wrote over the app's one as theirs, tests first

## 3. Uninstall

- [x] 3.1 Uninstall at the end of the macOS, Linux and Windows scripts and check nothing is left
- [x] 3.2 Leave the Windows script before Java starts, so uninstalling exits with code 0, and check a failed command keeps its exit code

## 4. Scripts

- [x] 4.1 Fix the race of #463 in `smoke-homebrew.sh`
- [x] 4.2 Run `shellcheck` on every script in `.github/` in the `Static analysis` job and fix what it finds

## 5. Docs and integration

- [x] 5.1 Update the packaged smoke test section of `docs/process/release.md` and `docs/process/release.es.md`
- [x] 5.2 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`
- [x] 5.3 Run `Release candidate` by hand on the branch and verify every smoke job passes
