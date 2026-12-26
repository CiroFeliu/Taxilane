# Design

## Context

The checks mix two things: driving the installed app, which depends on the system, and judging the result, which doesn't. Windows copied both to change the first.

On Windows the driving has to stay in PowerShell. The app and `taxilane.cmd` must start with the `PATH` a new session reads from the registry, without what Git Bash adds to the environment, and uninstalling must go through `cmd`, where a script that deletes itself behaves differently.

## Decisions

### `check-*.sh` is what every system runs

| Script | Judges | Run by |
|---|---|---|
| `check-doctor.sh` (as today) | the output of `taxilane doctor --json` | every system |
| `check-window.sh <version> <file>` | the version the window wrote and no `UNHANDLED_ERROR` in the log | every system |
| `check-hooks.sh <repository> <work folder>` | the three hooks, their output, the calls to Herdr and no `BACKGROUND_TASK` in the log | every system |
| `check-items.sh installed\|removed <init script>` | the hooks, both guides, the init script and, once removed, `~/.taxilane` | every system |
| `open-window.sh` (from `check-window.sh`) | that the app ends in time | macOS and Linux |
| `run-uninstall.sh` (from `check-uninstall.sh`) | that the command is gone and a second run finds nothing | macOS and Linux |
| `prepare-herdr.sh` (from `check-hooks.sh`) | nothing: writes the stand-in `herdr` | macOS and Linux |

The name tells which is which, so the rule "every `check-*.sh` is run by the three systems" needs no exceptions.

An item added to `check-items.sh` that a system's script forgets to install fails there, in `installed`. That is the opposite of today, where forgetting leaves it green.

Discarded: running the whole of `check-window.sh` and `check-uninstall.sh` in Git Bash. The app would no longer start as a user starts it, `pgrep` isn't in Git for Windows, and `taxilane.cmd` would stop being what uninstalls.

### The whole hooks check is shared, not only the expected calls

The issue proposes one file with the calls expected from Herdr that both versions read. Claude Code runs the hooks in Git Bash on Windows, so the whole script can run there, and nothing is left to drift.

Its caller prepares the `PATH`, with the stand-in `herdr` first and the folder of `taxilane` as that system finds it. On Windows that is the session's `PATH`, so the check still proves that Git Bash finds `taxilane` through the registry. The stand-in stays compiled there, because Taxilane only finds `herdr.exe`. Both stand-ins write to `SMOKE_HERDR_CALLS`.

Discarded: a data file with the patterns. PowerShell would keep its own way of running the hooks, waiting and reading the log, which is where the drift was.

### The rules must be on standard output

Claude Code adds only a hook's standard output to the session. `check-hooks.sh` keeps standard error in its own file, shown on failure.

### `BACKGROUND_TASK` is judged after the hooks

`check-hooks.sh` looks for it once "done" has arrived, as Windows does. The watch of the Herdr app's worktrees writes the same kind, but does nothing on a runner without the Herdr app.

### The barrier is a test that runs on every pull request

`.github/tests/smoke-checks-test.sh` runs the shared checks with an empty `HOME` of its own and a stand-in `taxilane`, never the installed one. For each it covers a case that passes and the ones that must fail, including `BACKGROUND_TASK` and rules on standard error. It also fails when a `check-*.sh` isn't run, directly or through another script, by each of `smoke-macos.sh`, `smoke-linux.sh` and `smoke-windows.ps1`.

It is a step of the `Tests` jobs of the three systems, so Git Bash's differences (paths, line endings of `jq`) show on a pull request instead of on a release branch.

Discarded: an architecture test in Kotlin. It could compare names, but not run the checks.

A copy written inside `smoke-windows.ps1` alongside the shared check can't be told apart from legitimate code, so that is left to review.

## Risks

- `smoke-windows.ps1` can't be run on a developer's Mac, and pull requests don't run it. Only `Release candidate` does, started by hand on the branch, which needs the maintainer's approval. Without that run, the change to the script is unverified.
- `check-hooks.sh` needs `jq` on the `PATH` of a new Windows session. The runner's image includes it; the same run confirms it's on that `PATH`.
- macOS and Linux may show a `BACKGROUND_TASK` nobody had seen. It would be a real bug, reported apart.
- #511 also edits `docs/process/release.md`, in another section.
