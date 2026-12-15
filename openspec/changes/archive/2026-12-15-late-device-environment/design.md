# Design

## Context

`taxilane hook session-start` resolves the worktree's environment once and appends `export` lines to `$CLAUDE_ENV_FILE`, which Claude Code sources before every Bash command of the session. When the environment is empty (an emulator or simulator repository before its first start) it writes nothing. Device variables come from three places that change after the session starts:

- The emulator's console port and the simulator's UDID, kept in the worktree's `taxilane-env.json` in its Git administrative directory (`ANDROID_SERIAL`, `IOS_SIMULATOR_UDID`).
- Physical device leases, in the machine's `device-leases.json` (`TAXILANE_ANDROID_DEVICE_SERIAL`, `TAXILANE_IOS_DEVICE_UDID`, and their `SHOGUN_*` copies kept until the legacy transition ends; issue #351 removes those and is out of scope here).
- Custom pool leases, in the machine's `pool-leases.json` (the variables each pool declares).

A device can be acquired or released by another process: the pool releases `TASK-1`'s emulator from `TASK-2`'s `taxilane emulator start`, possibly in another repository.

## Goals / Non-Goals

**Goals:**
- Every shell command of a Claude Code session sees the devices the worktree holds at that moment, without restarting the session.
- No measurable cost per command while nothing changes.

**Non-Goals:**
- Agents other than Claude Code: they have no per-command environment file; they keep the `export` line that `emulator start` and `device acquire` already print.
- Changing `taxilane env`, Herdr's workspace environment or the `envFile`.
- Removing the `SHOGUN_*` variables (#351).

## Decisions

### A live file sourced from `$CLAUDE_ENV_FILE`

The session start hook deletes any live file an earlier session left and appends one line: source `<admin>/taxilane-session.sh` when it exists, otherwise run `taxilane hook session-env '<worktree>'` and then source it. The live file holds `unset` for every name that depends on an acquisition followed by `export` lines for the current values of those names only, taken from the environment resolved without reserving, so every precedence rule of the resolver (declared `env` over providers, approval) still applies and no other variable can come back through it. The static `export` lines leave those names out, so a stale value is never re-exported.

Alternatives: printing an `export` line for the agent to run (already done: each Bash call is a new shell, so it's lost); running `eval "$(taxilane env)"` before every command (~0.25 s of JVM start per command); writing the file from every place that acquires or releases (emulator, simulator, pool release from another process, physical devices, custom pools, desktop app, `clean`): many writers in several layers, and one missed path leaves a session wrong.

### The live file checks its own freshness

The live file starts with a test, using only shell builtins, that is true when a watched file that existed at the refresh is gone or newer than the live file (`[ ! -e f ] || [ f -nt live ]`), or a watched file that didn't exist now does (`[ -e f ]`). The watched files are the worktree's `taxilane-env.json` and the machine's `device-leases.json` and `pool-leases.json`: every acquisition, release and lease renewal writes or removes one of them, whatever process does it. The stores remove a file when its last entry goes, which a plain `-nt` would miss. When the test is true, the file runs the refresh and sources the new file, with a guard variable so a failed refresh falls back to the values already in the file instead of looping.

The refresh stamps the live file with a whole second before the second it started in. `-nt` compares whole seconds in macOS `/bin/sh` and in `dash`, and a reservation written while the refresh resolves must still look newer, so the next command refreshes again. The cost is at most one extra refresh in the second after a change.

A recorded simulator that no longer exists is left out, as the resolver does when it reserves, so the session never gets the UDID of a deleted simulator. This lists simulators only during a refresh.

### Names that depend on an acquisition

They are the variables of on-demand provider contributions (emulator, simulator), the physical device variables with their legacy copies, and the variables of the repository's custom pools, minus the names `env` or the multirepo's shared variables override. Core computes them, next to the resolver, so the session start hook and the refresh agree.

### When the line is written

In a registered project, when the repository declares the emulator or simulator provider or a custom pool. Physical devices are borrowed from mobile repositories, which have one of the first two; a session in another repository that borrows one keeps today's behaviour. Otherwise session start behaves as today. The line names the files with absolute paths quoted for POSIX shells; it works in `bash` and `zsh`, which Claude Code uses.

## Risks / Trade-offs

- [Claude Code changes how it uses `$CLAUDE_ENV_FILE`] → The behaviour is documented for SessionStart hooks; an end-to-end check in the CLI's e2e tests sources the written file in `sh` twice around an acquisition.
- [A reservation written while a refresh resolves] → The live file is stamped before the refresh started, so the write still looks newer.
- [`taxilane` missing or failing while a watched file changed] → Every command retries the refresh (a failed process start, a few milliseconds) and runs with the last values.
- [Physical Android variables query `adb` on refresh] → Only when a lease file changed, never per command.
- [A session in a worktree of a repository whose `.taxilane.json` changes] → Out of scope, as today.

## Migration Plan

Sessions started before the update keep their snapshot; new sessions get the line. No stored data changes. The live file lives in the Git administrative directory, so it goes with the worktree.
