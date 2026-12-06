# Tasks

## 1. Core use case

- [x] 1.1 Add `GuideAgentPaths` in `core` (Codex from `CODEX_HOME` or `~/.codex`, Gemini `~/.gemini/GEMINI.md`) and make `TaxilaneCli.guideAgentPath` delegate to it; verified by unit tests for both agents and an unset/blank `CODEX_HOME`, and the existing `guide` CLI tests passing.
- [x] 1.2 Expose `HerdrPluginHealth.removalStep(status)` returning the unlink or uninstall step for an installed plugin and `null` otherwise; verified by unit tests with `FakeHerdrClient` for linked, installed, missing and no-Herdr cases.
- [x] 1.3 Add `MachineUninstall` with `preview()` (present items in order: Claude hooks, Codex guide, Gemini guide, Gradle init script, app-created launcher, `~/.taxilane` last, plus the Herdr note) and `apply(items)` (removes each, catches each failure, returns outcomes); verified by unit tests covering every item present and absent, a foreign launcher kept, the launcher skipped on a Homebrew install, an unreadable Claude settings file failing while the rest are removed, an empty preview on a clean machine, and the folder removed after the launcher. Keep `core` at 100% lines and within its branch rule.

## 2. CLI command

- [x] 2.1 Add `UninstallCommand` (`--yes`/`-y`, `--json`, usage errors for other arguments) parsed from `uninstall`, dispatched from `TaxilaneCli` with one line, help in `CliHelp` and `taxilane help uninstall`; verified by argument parsing tests.
- [x] 2.2 Implement the command in its own file: refuse with exit `1` while the app holds its lock (probing only when the lock file exists), print the items, ask `[y/N]` unless `--yes`, apply, print outcomes and notes, exit `1` on any failure, say there is nothing to remove when the preview is empty; JSON output in `UninstallJson.kt`. Verified by `TaxilaneCli` tests for each spec scenario of `machine-uninstall` (answered no, `--yes`, nothing left, `--json` preview and applied, failure exit `1`, app open, Herdr note).
- [x] 2.3 Add a CLI end-to-end test that installs hooks, guide blocks and the init script in a temporary home and runs `uninstall --json` (never `--yes`, see design): every sandbox item is listed and kept, and a clean home lists nothing and gets no `~/.taxilane`; verified by `./gradlew :cli:e2eTest`.
- [x] 2.4 Document `taxilane uninstall` in `docs/guide/cli.md` and `docs/guide/cli.es.md`; verified by `mkdocs build --strict` (or the docs workflow's build command).

## 3. Desktop app

- [x] 3.1 Wire `MachineUninstall` in `AppContainer` and add `UninstallState` (preview, confirm, cancel, failures) in `ui/shell`; verified by unit tests: cancel removes nothing, confirm releases the lock and calls exit on success, a failure re-acquires the lock and exposes the failed items.
- [x] 3.2 Add the "Uninstall Taxilane…" button and confirmation dialog to the preferences window, with English and Spanish strings, quitting through `exitApplication()` without saving window bounds; verified by a UI test that opens the dialog, lists the items and cancels, and by `./gradlew :desktopApp:test`.

## 4. Packaging

- [x] 4.1 Add the `zap` stanza (quit, `/bin/sh` guarded script, trash `~/.taxilane`) to `.github/homebrew/taxilane.rb`; verified by `render-cask.sh` output and `brew style`/`ruby -c` on the rendered cask.
- [x] 4.2 Make `.github/smoke/smoke-homebrew.sh` install the hooks and init script with the installed `taxilane`, then run `brew uninstall --zap --cask` and check the app, link, hooks, init script and `~/.taxilane` are gone; verified by `bash -n` and review (the script runs in the release-candidate workflow).
- [x] 4.3 Add the `$cmd`-guarded `pre_uninstall` to `.github/scoop/taxilane.json` and make `.github/smoke/smoke-scoop.ps1` check the setup is gone after `scoop uninstall`; verified by `render-manifest.sh` producing valid JSON (`jq .`) and review.
- [x] 4.4 Update the `homebrew-cask-distribution` and `windows-package-distribution` docs where packaging is described (`docs/process/release.md` and `.es.md` if they list the cask's stanzas); verified by review.

## 5. Installation guide and checks

- [x] 5.1 Add an "Uninstall" section to `docs/guide/installation.md` and `docs/guide/installation.es.md` with one command per channel (Homebrew zap, Scoop, winget/`.msi`, `.deb`, `.zip`) and the note to quit the app first; verified by `mkdocs build --strict`.
- [x] 5.2 Run `./gradlew test koverVerify` and fix any coverage or architecture rule failure; verified by a green run.

## Workflow follow-up

- Run `code-review high` on the uncommitted change and fix what holds up.
- Archive the change with `/openspec-archive-change` and update `docs/roadmap.md` and `docs/roadmap.es.md`.
- Implementation commit, push, bring the branch up to date with `develop`, open the PR with `--base develop --assignee CiroFeliu` and `Closes #359`, set issue #359 to In review.
