# Design

## Context

- `HerdrPluginHealth(herdr).status()` already classifies the plugin as `INSTALLED`, `DISABLED`, `BROKEN`, `MISSING` or `UNKNOWN`, from `herdr plugin list --json`. It returns `null` without Herdr and turns Herdr's errors into `UNKNOWN`. `hooks status`, Settings and the uninstall use it.
- `CheckInstallationUseCase` is shared by the CLI, the app's window and the diagnostic report. It receives Herdr only as `herdrLocation: () -> String?`.
- `AppContainer.kt` is exactly at its length cap (1015 lines) and `TaxilaneCli.kt` is 2 lines under its own. Caps are never raised.
- `InstallationFinding` is sealed, so a new finding must be given its texts in core's `InstallationReportText` and in the app's two languages.

## Goals / Non-Goals

**Goals:**

- One detection of the plugin's state for every place that reports it.

**Non-Goals:**

- Reinstalling from `doctor` or the installation window.
- Changing `hooks status`, the hooks section of Settings or `ClaudeHooksState`.
- Checking the plugin's version against Taxilane's.

## Decisions

### The use case receives the Herdr port instead of its location

`herdrLocation: () -> String?` becomes `herdr: HerdrClient`. The use case reads the location from it and builds `HerdrPluginHealth(herdr)` for the plugin's state. The wiring in `TaxilaneCli.kt` and `AppContainer.kt` changes one line for another, so neither file grows.

- Alternative: a new `herdrPlugin: suspend () -> HerdrPluginStatus?` parameter. Rejected: it adds a line to `AppContainer.kt`, which has none left, and lets the two Herdr values come from different clients.

The plugin is only checked when the location was found, so the report never says "Herdr not found" next to a plugin state. An unexpected exception becomes `UNKNOWN` with its message, like the other guarded checks.

### One new finding that carries the existing status

`InstallationFinding.HerdrPluginCheck(status: HerdrPluginStatus)`, with the id `herdr-plugin`, placed after Herdr and before Orca. Extending `AgentTool` was rejected: it would put plugin fields on Claude Code and Orca.

| Plugin state | Check state | Why |
|---|---|---|
| `INSTALLED` | passed | |
| `DISABLED` | passed, saying so | The user disabled it, and `hooks install --herdr` leaves it alone too |
| `BROKEN` | warning | Provisioning from Herdr silently stopped, but Taxilane itself works |
| `MISSING` | warning | Worktrees created from Herdr aren't provisioned, and we don't know how each user creates theirs |
| `UNKNOWN` | warning | Herdr is there but couldn't answer |

Reporting `MISSING` as not found, like an optional tool, was considered, since worktrees created from Taxilane don't need the plugin. Rejected: Taxilane can't tell how each user creates their worktrees, so it always warns. Failing on `BROKEN` was rejected because the specification keeps failures for what stops Taxilane from working, and it would turn `doctor`'s exit code into 1.

### Texts

Core's texts go in a file of their own, `HerdrPluginReportText.kt`, as `NotificationHelperReportText.kt` does, with one dispatch line per function in `InstallationReportText.kt`. The app's summaries reuse `herdrPluginStatus(state)` from each language's strings, so the window and Settings use the same words. They add Herdr's warnings and the folder. The fixes are new texts.

### A Herdr that can't be started isn't a missing one

`CliHerdrClient` reported every launch failure as "Herdr isn't installed", which would contradict the line above that says where Herdr is. It now says so only when the binary isn't found, and otherwise gives the launch error. `hooks status` and Settings benefit too.

### The legacy plugin

A machine that still has only `shogunai.worktrees` reads as `MISSING`, as in `hooks status`. The summary says only that Taxilane's plugin isn't installed, without claiming that nothing is provisioned. The migration notice every command prints already points to `taxilane migrate`, which replaces it.

### Tests

Everything runs on `FakeHerdrClient`, which gains a `location` parameter, and on the JSON fixtures of `CliHerdrClientTest`. No test or manual check runs a `herdr` command that writes, nor `taxilane hooks install --herdr` against the real Herdr. This adds a feature rather than fixing a design problem, so it needs no new barrier: the sealed finding already stops compilation where a text is missing.

## Risks / Trade-offs

- [Herdr may not list its plugins while its server is stopped; this wasn't tried, since it would mean touching a real server] → If so, the check warns with Herdr's message and doesn't fail, the same as `hooks status` says today.
- [A `herdr` that hangs slows the check] → `CliHerdrClient` already limits the command's time, and the timeout becomes a warning.
- [The diagnostic report now includes the plugin's folder] → The report passes every installation line through the app's redaction, whose path pattern stops at a space, so the report hides the plugin's folder whole first.
- [Other branches are changing the hooks panel and the CLI] → This change doesn't touch the panel, and its edits to shared files are one line each.
