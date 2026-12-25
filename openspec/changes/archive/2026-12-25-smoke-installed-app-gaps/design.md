# Design

## Decisions

### The window check starts the app as a user does

With `TAXILANE_SMOKE_TEST_WINDOW=<file>` the app goes through its normal start and opens its normal window. Once the window is showing and the shell has drawn a frame, it writes its version to the file and quits. The script waits up to 180 seconds for the file, compares the version with the installer's, and checks that the process ended and that the diagnostics log has no error.

Discarded: opening a window from the smoke-test mode, which would skip the start this check is for. Also discarded: looking for the window from outside, which needs accessibility permissions on macOS.

On Linux the app runs under `xvfb-run`. `main.kt` is at its length cap, so code moves out of it to make room for the dispatch.

### The hooks run from the settings file

The scripts read the commands of `SessionStart`, `Notification` and `Stop` from Claude Code's `settings.json` and run each with the shell Claude Code uses, instead of naming them. A hook installed with a command that doesn't run then fails the job.

On Windows Taxilane only finds `herdr.exe`, so the script compiles a small stand-in with Windows PowerShell's `Add-Type`.

### Windows gets a second launcher for Git Bash

The first run of `Release candidate` failed on Windows with `taxilane: command not found`. Claude Code's documentation says a hook's command runs in Git Bash on Windows, and in PowerShell only when Git Bash isn't installed. The app wrote only `taxilane.cmd`, which `cmd` and PowerShell find as `taxilane` but Git Bash doesn't, so the hooks failed for every `.msi` user with Git Bash.

The app now writes a `taxilane` shell script next to it, as npm does, that runs the same bundled runtime. Both are written and removed together. A script the user wrote as a workaround is kept and trusted. Only one of the two files, as earlier versions left `taxilane.cmd`, or two that run different installs read as broken, so `taxilane doctor` stops passing it and the app offers "Repair".

Discarded: writing `taxilane.cmd` in the hooks' commands, because the settings file would no longer be the same on every system and a project's shared settings would break on the others. Also discarded: `"shell": "powershell"` in the hooks, which only fixes Claude Code's hooks and not `taxilane` typed by an agent in Git Bash.

Scoop writes a shell script for each `.cmd` itself. Its job now runs `taxilane --version` in Git Bash to keep it so.

### The release build keeps the entry point of background commands

With the hooks running, the next run failed because the state never reached Herdr. `SelfCommandLauncher` starts background commands with the app's launcher on macOS and Linux, and on Windows, where `taxilane` runs `java.exe`, with the class `dev.taxilane.cli.MainKt`. Nothing in the desktop app calls that class's `main`, so ProGuard removed it from the release jars: `java -cp "app/*" dev.taxilane.cli.MainKt --version` answers that the class has no main method. The process starts, so no error reaches the diagnostics log. Tests and development builds don't go through ProGuard and never saw it.

A rule in `proguard-rules.pro` keeps it. The barrier is the hooks' check on Windows, the only one that runs the release jars this way. Discarded: starting `dev.taxilane.MainKt`, which the standalone `taxilane-<version>.zip` doesn't have.

### An update reaches those who already had the hooks

Someone who updates from 1.4.1 has `taxilane.cmd` and the hooks, but not the shell script, so their hooks still fail in Git Bash. The command reads as broken, but the notice above the board only looked at the hooks. It now also shows when the hooks are installed and their command is broken, with "Repair". Discarded: writing the script when the app starts, because the app doesn't change the user's machine without being asked.

### The Windows script is left before Java starts

`taxilane uninstall` deletes the `taxilane.cmd` it was started from. `cmd` goes back to the script when Java ends, doesn't find it and exits with 1 after uninstalling correctly, as `Release candidate` showed. The script now starts with a `goto` to a label that doesn't exist, which makes `cmd` leave the script and run the rest of the line, already read, as if it had been typed. npm's launchers do the same. The smoke test checks that a command that fails still returns its exit code.

Discarded: ending the line with `& exit /b`, which `Release candidate` showed also goes back to the script.

### The user's own taxilane.cmd wins over the app's shell script

When the user replaces `taxilane.cmd` with theirs, the shell script the app left no longer makes the command read as the app's, so it isn't reported as broken and removing keeps its folder on the `PATH`.

### The installation check fails only on failed checks

Tools missing from the runner, such as Claude Code and Herdr, read as `not_found` and are accepted. Any check in state `failed` fails the job and is named.

### Uninstalling comes last

It removes what the other checks use. The script installs the Codex and Gemini guides first, so every kind of item exists, then uninstalls, checks each path, and runs it again to see that nothing is left. On Windows it also checks the user's `PATH`.

### #463

The list of commands is read into a variable before `grep`, so `grep -q` can't close the pipe early under `pipefail`. `shellcheck` is added to `Static analysis` over every script in `.github/`: it reports this mistake (SC2337). The job downloads a pinned version and verifies its checksum, because the runner's own version may be older and not know that check.

## Risks

- WSL adds the Windows `PATH` to its own, so a WSL session without a Linux `taxilane` now finds the shell script, which can't run there because its paths are Windows ones. The command didn't work there before either; it needs a WSL machine to check a better answer.
- A window on a hosted runner may be slow or lack graphics acceleration. An Intel runner took more than 60 seconds once, with the same commit that had passed before, so the wait is 180 seconds, and the app's log is kept as an artifact.
- The smoke jobs take longer. Each has a 15-minute limit and takes under 3 minutes today.
- #453 adds checks to `taxilane doctor`. If it lands first, its new checks run here too.
