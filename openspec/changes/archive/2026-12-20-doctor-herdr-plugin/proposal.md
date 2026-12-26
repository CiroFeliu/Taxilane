# Proposal

## Why

A broken Herdr plugin fails silently: Herdr keeps listing it as enabled but stops running it, so the worktrees Herdr creates get no local files, ports or environment. `taxilane hooks status` and the hooks section of Settings already notice it, but the two places people go when something is wrong, `taxilane doctor` and Help › Check Installation…, only say whether Herdr itself is installed.

## What Changes

- The installation check gains a check for Taxilane's Herdr plugin, right after the one for Herdr, only when Herdr is found.
- A broken plugin is a warning with Herdr's own warnings and the folder it points to, and the fix: `taxilane hooks install --herdr`, or the app's Preferences › Claude Code.
- A missing plugin is a warning too, with the same fix.
- An installed plugin passes. A disabled one passes too, saying it's disabled, since the user disabled it.
- When Herdr can't list its plugins, the check warns with Herdr's message.
- `taxilane doctor --json` lists it with the id `herdr-plugin`. The diagnostic report includes it, as it includes every check.
- The check only reads. Reinstalling stays in `taxilane hooks install --herdr` and Settings.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `installation-check`: a new requirement for the Herdr plugin's check, and the list of programs the check may start includes listing Herdr's plugins.

## Impact

- `core`: `CheckInstallationUseCase`, a new `InstallationFinding`, the English report texts, `FakeHerdrClient`. `HerdrPluginHealth` is reused unchanged. `CliHerdrClient` tells a Herdr that can't be started from a missing one, and the diagnostic report hides the plugin's folder.
- `cli`: the wiring of `doctor` in `TaxilaneCli.kt`. No new command or option.
- `desktopApp`: the wiring in `AppContainer.kt` and the English and Spanish installation texts. The window itself doesn't change.
- Docs: the CLI and desktop app guides in both languages, and the roadmap bullet, removed when archiving.
