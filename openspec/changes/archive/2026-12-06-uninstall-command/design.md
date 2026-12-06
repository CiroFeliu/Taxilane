# Design

## Context

Each thing Taxilane adds to a machine already has its own removal code:

- Claude Code hooks: `ClaudeCodeHooks.previewUninstall`/`uninstall`, on the path from `ClaudeCodeHooks.userSettingsPath(CLAUDE_CONFIG_DIR, home)`.
- Guide blocks: `AgentInstructionsBlock.status`/`uninstall`, on paths the CLI computes in `TaxilaneCli.guideAgentPath` (`$CODEX_HOME/AGENTS.md` or `~/.codex/AGENTS.md`, and `~/.gemini/GEMINI.md`).
- Gradle init script: the `KmpTestWiring` port (`isInitScriptInstalled`, `initScriptPath`, `uninstallInitScript`).
- Command-line launcher: `CommandLineTool.status().installedByApp` and `remove()`, which also drops the Windows `PATH` entry. On Windows the shim lives in `~/.taxilane/bin`.
- `~/.taxilane`: `TaxilaneFiles.folder`; `FileManager.deleteRecursively` removes a folder.

The CLI's `TaxilaneCli.kt` is at its length cap, so the new command lives in files of its own with a dispatch line, like `OverlapCommand`.

## Goals / Non-Goals

**Goals:**
- One use case in `core` that both the CLI and the desktop app call, so they list and remove exactly the same items.
- Package managers reach it without ever running it on an upgrade.

**Non-Goals:**
- Removing Taxilane's Herdr plugin. It's installed through Herdr's own plugin system, and this repository's rule is not to run Herdr commands that write from Taxilane without the user seeing them; the uninstall prints the command instead.
- The legacy ShogunAi folder and launchers: `taxilane migrate` already handles them.
- Stopping simulators, emulators, daemons or agents Taxilane started; they belong to worktrees, which the uninstall doesn't touch.
- A `.deb` `prerm` hook: removing the package runs as root and can't know which users ran Taxilane. The guide tells the user to run `taxilane uninstall` first.

## Decisions

### A `MachineUninstall` use case with `preview()` and `apply(items)`
`core/domain/usecase/MachineUninstall.kt` takes `FileManager`, `KmpTestWiring`, `CommandLineTool`, an optional `HerdrPluginHealth`, and the paths (Claude settings, Codex and Gemini instructions files, Taxilane folder). `preview()` returns the present items in removal order (hooks, Codex guide, Gemini guide, init script, launcher, folder last) plus notes; `apply(items)` removes each one, catching its failure, and returns an outcome per item. The folder goes last because the Windows launcher lives in it and `CommandLineTool.remove()` must find it to drop the `PATH` entry.
Alternative: have the CLI call each existing command in turn. Rejected: the desktop app would need its own copy, and the lists could drift.

### Guide agents' paths move into `core`
A small `GuideAgentPaths` in `core` computes the Codex and Gemini instructions files from the environment and home. `TaxilaneCli.guideAgentPath` delegates to it, so `guide install` and `uninstall` can't disagree.

### Homebrew's link is never listed
The cask's `binary` stanza links `taxilane` to `Taxilane.app/Contents/MacOS/Taxilane`, the same target the app's "Install command-line tool" links to, and the app may put its link in the same Homebrew folder, so `CommandLineTool` can't tell them apart. `MachineUninstall` takes the install channel (`DetectInstallChannelUseCase`) and skips the launcher when it is `HOMEBREW`; `brew uninstall` removes the cask's link itself. Scoop isn't affected: its shim lives in Scoop's `shims` folder, and only a `taxilane.cmd` with the app's marker in `~/.taxilane/bin` counts as the app's, so skipping it there would leave the app's `PATH` entry behind.
Alternative: compare the link's folder with Homebrew's prefix. Rejected: the app can create its link there too.

### The end-to-end test never removes
`CommandLineTool` looks at the machine's real bin folders (`/opt/homebrew/bin`, `/usr/local/bin`), which the e2e sandbox can't redirect, and an early version of the test removed a developer's Homebrew link. The end-to-end test only runs `uninstall --json` without `--yes`: it checks every sandbox item is listed, and that a clean sandbox lists nothing and creates no `~/.taxilane`. Removal is covered by the unit tests with fakes. Running `--yes` end to end needs those folders to become configurable for tests first.

### Herdr note uses the existing removal step
`HerdrPluginHealth` gains a public `removalStep(status)` (the private `removal` it already has: `unlink` for a linked plugin, `uninstall` otherwise). The note prints `herdr <arguments>`. Reading the plugin list is read-only (`herdr plugin list --json`).

### The CLI refuses while the app is open, without creating `~/.taxilane`
It checks `AppInstanceLock.isHeldByAnyInstance()` only when the lock file exists, since probing the lock creates the folder. The app creates that file when it starts, so a missing file means it isn't running. Refusing avoids the app writing `settings.json` or `projects.json` back after the folder is gone, and on Windows the held lock file would make deleting the folder fail anyway.
Alternative: ask the running app to quit through the app request channel. Rejected: the request channel itself lives in `~/.taxilane`, and the app may be waiting on a confirmation; telling the user is simpler and predictable.

### The desktop app releases its lock, removes, then exits without saving
"Uninstall Taxilane…" lives in the preferences window, under the Claude Code section, as `UninstallState` + dialog in `ui/shell`. On confirm it releases the app instance lock, runs `apply`, and on full success calls `exitApplication()` directly, skipping the usual quit path that saves the window bounds into `settings.json`. On any failure it re-acquires the lock and shows the failed items; the app stays open.

### Homebrew: `zap`, not `uninstall_preflight`
`uninstall_preflight` also runs on `brew upgrade` and `brew reinstall` (Homebrew's `uninstall_artifacts` runs preflight blocks on every uninstall phase), so it would wipe the user's setup on each update. The `zap` stanza only runs with `--zap`. Current Homebrew dispatches `zap` directives together with `uninstall`'s, before removing the app (commit "cask: run zap and uninstall directives together"), so a `script:` there can still run the app. The stanza is:

```ruby
zap quit:   "dev.taxilane",
    script: {
      executable: "/bin/sh",
      args:       ["-c", '[ -x "$0" ] && "$0" uninstall --yes || true', "#{appdir}/Taxilane.app/Contents/MacOS/Taxilane"],
    },
    trash:  "~/.taxilane"
```

`quit` comes before `script` in Homebrew's directive order, so the app is closed and the CLI doesn't refuse. Going through `/bin/sh` keeps older Homebrew versions, which remove the app before the zap stanza, from failing on a missing executable: the script does nothing and `trash` still removes the folder.
Alternative: check `ARGV` for `--zap` inside an `uninstall_preflight` block. Rejected: it relies on Homebrew internals.

### Scoop: `pre_uninstall` guarded by `$cmd`
Scoop runs `pre_uninstall` and the `uninstaller` script on `scoop update` as well, and exposes the running command as `$cmd`. The manifest adds `"pre_uninstall": ["if ($cmd -eq 'uninstall') { & \"$dir\\taxilane.cmd\" uninstall --yes }"]`. `pre_uninstall` runs while the app's files are still there.

### Output
Text: one line per item, `  - <label>  <path>`, then `[y/N]`; after removing, `Removed <label>` or `Couldn't remove <label> (<path>): <reason>` per item, and the notes. JSON: `{"applied": bool, "items": [{"kind", "path", "outcome": "pending|removed|failed", "error"?}], "notes": [...]}`, built in `UninstallJson.kt`. `kind` is one of `claude-hooks`, `codex-guide`, `gemini-guide`, `gradle-init-script`, `command-line-tool`, `taxilane-folder`.

## Risks / Trade-offs

- [Windows: deleting `taxilane.cmd` while `cmd.exe` is running it can print "The batch file cannot be found." after the command ends] → harmless; the removal already happened, and the guide mentions it.
- [Something in the CLI's start-up creates `~/.taxilane` before the uninstall runs, breaking the second-run no-op] → an end-to-end test runs `uninstall --json` against a clean temporary home and checks the folder is still absent.
- [The desktop app's background work writes into `~/.taxilane` between the deletion and `exitApplication()`] → the window is a few milliseconds; the next run of `taxilane uninstall` cleans it.
- [Old Homebrew without combined zap dispatch leaves hooks and guide blocks behind] → the guide says to run `taxilane uninstall` first if Homebrew is older, and `trash` still removes the folder.
- [Scoop's `$cmd` variable changes in a future Scoop] → the smoke test on Windows runs `scoop uninstall` and checks the setup is gone.
