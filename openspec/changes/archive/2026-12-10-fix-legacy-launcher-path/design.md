# Design

## Context

`CommandLineTool.replaceLegacyLauncher()` calls `install()`, which already returns a `CommandLineToolInstallation` with `folderOnPath` and `restartNeeded`, and throws it away. The migration step (`LegacyMigrationSteps.replaceLauncher`) is typed `Result<Unit>`, so the use case can't report anything about the new command. The same step runs from `taxilane migrate`, from the desktop app's "Migrate" action and, through `replaceUserIntegrations()`, at the desktop app's startup.

## Goals / Non-Goals

**Goals:**
- Never leave the shell without a working `shogun` or `taxilane` command after replacing the launcher.
- Carry the Windows restart need up to the migration report.

**Non-Goals:**
- Choosing a different folder for the `taxilane` link, or editing shell profiles to add `~/.local/bin` to the `PATH`.
- The hooks step of the migration (#384).

## Decisions

- **Keep the legacy links and fail the step when the new folder isn't on the `PATH` (macOS and Linux).** `replaceLegacyLauncher()` installs `taxilane` first, then throws a new `CommandLineToolError.FolderNotOnPath(folder)` before touching any legacy link. The failure reaches the report through the existing `failed` list with a reason that names the folder, and the launcher stays a leftover, so the next migration retries once the user fixed the `PATH`. Alternative discarded: replacing the legacy link by the transition command anyway. The transition script runs `taxilane` from its own folder or from the `PATH`, so it would fail exactly like the deleted link.
- **Only folders confirmed on the shell's `PATH` count.** `HostPath` lists the usual install folders (`/opt/homebrew/bin`, `/usr/local/bin`, `~/.local/bin`, `~/.cargo/bin`) as on the `PATH` when it reads the process `PATH` (the CLI) or falls back after the login shell fails, so `~/.local/bin` always looked reachable from the CLI. `HostPath` now names those added folders `guessed`, and its `confirmed` list leaves them out. `CommandLineTool` takes `confirmedPathFolders` for the replacement guard and prefers a writable confirmed folder for the new link, falling back to the old choice. Alternative discarded: dropping the usual folders from `HostPath`, which would change every installation check run from the CLI or a Dock-launched app.
- **Legacy links off the `PATH` are replaced anyway.** The guard only fires when at least one legacy link is in a confirmed `PATH` folder: keeping a link that never worked from the shell protects nothing, and failing would leave a leftover that no migration can clean.
- **`CommandLineTool.forHost` builds the tool from the host environment.** The CLI's `Main.kt`, `TaxilaneCli` and the desktop `AppContainer` each built it by hand, and the transition command path was duplicated. The factory takes an `AppPackage` (launcher and resources) and keeps the three wirings under their length caps.
- **The `taxilane` link stays installed when the step fails.** It is harmless, it is what the user needs once the folder is on the `PATH`, and `install()` already reuses its own link on the next run.
- **`replaceLegacyLauncher()` returns `Result<CommandLineToolInstallation>`, and `LegacyMigrationSteps.replaceLauncher` follows.** The use case records `restartNeeded` in its outcome and `LegacyMigrationReport` gains `restartNeeded: Boolean = false`. On Windows the value is `!folderOnPath`: `installShim()` always says a restart is needed, but a process that already sees the folder doesn't need one. On macOS and Linux a successful replacement never needs a restart. Alternative discarded: a separate notes list in the report, more general than the single fact the migration needs today.
- **Where it is shown.** `LegacyText.report` adds a restart line and `LegacyText.json` a `restartNeeded` field; the desktop notice shows the line next to the commit hint, from a new `leftoversRestart` string in English and Spanish. At startup `replaceUserIntegrations()` keeps returning only failures: the app's command line tool status already tells the user to restart when the folder is in the user `PATH` and not in the process.

## Review findings left out

- A `taxilane` reachable through another `PATH` entry (a package manager link) doesn't stop the guard when the new link lands off the `PATH`. Packaged installs from Homebrew, Scoop or winget install their own `shogun` transition command, so the case needs the app installed by hand and a separate `taxilane` on the `PATH`.
- The failure reason is English in the Spanish desktop app, like every other migration failure: `LegacyMigrationFailure` carries a text, not a typed error. Translating failures is a change of its own.
- After a failed step the text report also prints the leftover under "Left:" with its planned action. That predates this change and affects every failing step.

## Risks / Trade-offs

- [A machine where `~/.local/bin` is never added to the `PATH` keeps reporting the launcher as failed at every startup] → That is the intended signal: the reason says what to do, and the `shogun` command keeps working meanwhile.
- [`taxilane migrate --json` gains a field] → Additive; existing consumers ignore it.
