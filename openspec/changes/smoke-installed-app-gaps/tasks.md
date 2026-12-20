# Tasks

## 1. Window of the installed app

- [ ] 1.1 Add the window check to `desktopApp`'s `smoke/`, tests first, moving code out of `main.kt` to stay under its cap
- [ ] 1.2 Open the window from the macOS, Linux and Windows scripts and check the version, the exit and the diagnostics log
- [ ] 1.3 Verify the check fails on an app made to fail when opening its window

## 2. Installation check and hooks

- [ ] 2.1 Run `taxilane doctor --json` on every operating system and fail on any failed check
- [ ] 2.2 Run the hooks from `settings.json` on macOS and Linux, and check "needs you" and "done" reach the stand-in `herdr`
- [ ] 2.3 Do the same on Windows with a compiled stand-in `herdr.exe`

## 3. Uninstall

- [ ] 3.1 Uninstall at the end of the macOS, Linux and Windows scripts and check nothing is left

## 4. Scripts

- [ ] 4.1 Fix the race of #463 in `smoke-homebrew.sh`
- [ ] 4.2 Run `shellcheck` on every script in `.github/` in the `Static analysis` job and fix what it finds

## 5. Docs and integration

- [ ] 5.1 Update the packaged smoke test section of `docs/process/release.md` and `docs/process/release.es.md`
- [ ] 5.2 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`
- [ ] 5.3 Run `Release candidate` by hand on the branch and verify every smoke job passes
