# Tasks

## 1. The app's worktrees folder and the origin

- [x] 1.1 Add the `HerdrAppConfigSource` port, the `HerdrAppSettingsFile` adapter (`HERDR_APP_HOME`, `~/.config/herdr-app/settings.json`, `worktrees.directory`, `~` expansion, default `~/.herdr/worktrees`), its fake, and wire it in `EnginePorts`/`HostEnginePorts`. Verify: adapter tests for set, missing, invalid and unset folder.
- [x] 1.2 Add `WorktreeOrigin.HERDR_APP` and extend `classifyOrigin` with the app's folder and the runner-in-use preference. Verify: `WorktreeOverviewTest` scenarios for app-only, shared folder with each runner in use, and unchanged Herdr/Orca/Taxilane cases.
- [x] 1.3 `taxilane status`: pass the app's folder and runner in use, label `herdr-app`. Verify: CLI tests for the text line and `--json`.
- [x] 1.4 Desktop app: `ProjectWorktrees` holds the app's folder and the preference; `WorktreeListPane` and `WorktreeDetailPane` pass them; "Herdr app"/"App de Herdr" in `originLabel` and the i18n tables. Verify: `WorktreeRowModelTest` labels and a `ProjectWorktreesTest` for the folder; the file caps hold.

## 2. Provisioning marker and removal record

- [x] 2.1 Write `taxilane-provisioned` in the worktree's Git admin folder from the shared provisioning step, and read it, through `ProvisioningRecordStore`. Verify: store tests with `InMemoryFileManager`/a temp folder; a provisioning test sees the marker after `taxilane new` and `taxilane provision`.
- [x] 2.2 Add the watch's state store (`~/.taxilane/herdr-app-worktrees.json`, `VersionedJsonFile`) with seen checkouts and `removedByTaxilane`, plus its fake. Verify: store tests for empty, round trip and a newer schema.
- [x] 2.3 The removal engine records removed paths inside the app's folder. Verify: removal tests for a path inside and outside the folder, from the desktop and CLI paths.

## 3. The sync use case

- [x] 3.1 `SyncHerdrAppWorktreesUseCase`: list `<folder>/*/*` checkouts, first-run baseline, two-run confirmation, provision new unmarked checkouts of projects (approval SKIP), delete merged branches of gone checkouts not removed by Taxilane, prune old removal entries, report failures. Verify: unit tests for every scenario in `specs/herdr-app-integration/spec.md` ("Provision the worktrees…" and "Delete the merged branch…"), 100% lines and branches.

## 4. The desktop watch

- [x] 4.1 `HerdrAppWorktreeWatch` started with the app, running the use case on the unfocused cadence only while the Herdr app is detected, off the interface thread, writing failures to the diagnostics log and refreshing the affected shown project. Verify: watch tests with a fake clock and fake use case; `AppContainer.kt` gets only wiring lines.

## 5. Multirepo `opened`

- [x] 5.1 `multirepoAgentOpenJson` emits `opened` for Herdr app. Verify: `CommandJsonTest` for Herdr app opened and focused; Orca still omits it.

## 6. Docs and checks

- [x] 6.1 `docs/agents.md` and `docs/agents.es.md`, "Herdr app" section: provisioning and branch deletion of the app's checkouts, its limits; the origin list where docs mention it. Verify: `mkdocs build --strict`.
- [x] 6.2 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`. Verify: all pass.
- [x] 6.3 Check with the real apps, read-only: the app's real `settings.json` sets no `worktrees.directory`, so its folder is `~/.herdr/worktrees`, which holds no checkout yet. Creating and removing a worktree with the app's "New worktree"/"Remove worktree" while the desktop app runs needs writes in the real app, so it goes to the pull request's test plan for the maintainer. Verify: reported in the handoff.

## Workflow follow-up

- `code-review high`, archive (roadmap: remove the provisioning bullet of "The Herdr app, beyond opening worktrees" in both languages), implementation commit, push, update with `develop`, PR against `develop`.
