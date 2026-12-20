# Design

## Decisions

### The window check starts the app as a user does

With `TAXILANE_SMOKE_TEST_WINDOW=<file>` the app goes through its normal start and opens its normal window. Once the window is showing and the shell has drawn a frame, it writes its version to the file and quits. The script waits up to 60 seconds for the file, compares the version with the installer's, and checks that the process ended and that the diagnostics log has no error.

Discarded: opening a window from the smoke-test mode, which would skip the start this check is for. Also discarded: looking for the window from outside, which needs accessibility permissions on macOS.

On Linux the app runs under `xvfb-run`. `main.kt` is at its length cap, so code moves out of it to make room for the dispatch.

### The hooks run from the settings file

The scripts read the commands of `SessionStart`, `Notification` and `Stop` from Claude Code's `settings.json` and run each with the shell Claude Code uses, instead of naming them. A hook installed with a command that doesn't run then fails the job.

On Windows Taxilane only finds `herdr.exe`, so the script compiles a small stand-in with Windows PowerShell's `Add-Type`.

### The installation check fails only on failed checks

Tools missing from the runner, such as Claude Code and Herdr, read as `not_found` and are accepted. Any check in state `failed` fails the job and is named.

### Uninstalling comes last

It removes what the other checks use. The script installs the Codex and Gemini guides first, so every kind of item exists, then uninstalls, checks each path, and runs it again to see that nothing is left. On Windows it also checks the user's `PATH`.

### #463

The list of commands is read into a variable before `grep`, so `grep -q` can't close the pipe early under `pipefail`. `shellcheck` is added to `Static analysis` over every script in `.github/`: it reports this mistake (SC2337). The job first checks that the runner's version does too, with the old line as a fixture, and installs a pinned version if it doesn't.

## Risks

- A window on a hosted runner may be slow or lack graphics acceleration. The wait is 60 seconds, and the app's log is kept as an artifact.
- The smoke jobs take longer. Each has a 15-minute limit and takes under 3 minutes today.
- #453 adds checks to `taxilane doctor`. If it lands first, its new checks run here too.
