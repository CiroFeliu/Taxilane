# Proposal

## Why

`smoke-windows.ps1` has its own version of `check-window.sh`, `check-doctor.sh`, `check-hooks.sh` and `check-uninstall.sh`, and the copies have drifted. A check added to one leaves the other systems green without it (#523).

Comparing them line by line, these are the differences that don't come from the system itself:

| Check | Windows | macOS and Linux |
|---|---|---|
| A background command that couldn't start (`BACKGROUND_TASK` in the diagnostics log) | fails | not looked at, although the spec asks for it on every system |
| The workflow rules of the `SessionStart` hook | must be on standard output, the only one Claude Code reads | accepted on standard error too |
| The hooks are in the settings before uninstalling | not looked at | fails when they aren't, so their removal is really checked |

The window and `taxilane doctor` checks still judge the same things, written twice.

## What Changes

- What each check judges is written once, in `check-*.sh`, and Windows runs those scripts with Git Bash, as it already does with `check-worktree.sh`.
- Starting the app, running `taxilane.cmd` and reading the registry stay in each system's script.
- The strictest version of each difference above applies to every system.
- A new test runs the shared checks with a stand-in `taxilane`, on Linux, macOS and Windows, on every pull request, and fails when a system's script stops running one of them.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `packaged-smoke-test`: the systems share the checks of the installed app, a background failure fails every system, and the shared checks are tested on every pull request.

## Impact

`.github/smoke/`, a new test in `.github/tests/`, one step in `.github/workflows/test-suite.yml`, and the packaged smoke test section of `docs/process/release.md` and `release.es.md`. No code of the app or the command line changes.

## Non-goals

- The comparison of the smoke-test mode's report (`report.sh` and `Expect-Report`): what each system expects is different.
- The Homebrew and Scoop jobs.
- `release.yml`, which another change is editing.
