# Tasks

## 1. Core check

- [ ] 1.1 Give `FakeHerdrClient` a `location` parameter (`null` by default) and verify the existing core and CLI tests still pass
- [ ] 1.2 Write the tests in `CheckInstallationUseCaseTest` for the five plugin states, Herdr not found (no plugin check), an unexpected exception, the order of the checks and that `pluginSteps` stays empty; verify they fail before 1.3
- [ ] 1.3 Add `InstallationFinding.HerdrPluginCheck`, replace `herdrLocation` with `herdr: HerdrClient` in `CheckInstallationUseCase`, and report the plugin after Herdr using `HerdrPluginHealth`; verify the tests of 1.2 pass
- [ ] 1.4 Add `HerdrPluginReportText.kt` with the summary and fix of each state, dispatched from `InstallationReportText.kt`; verify with tests of every state, with and without folder and warnings

## 2. Command line

- [ ] 2.1 Pass `herdr` to the use case in `TaxilaneCli.kt` without growing the file; verify `DoctorCommandTest` covers a broken plugin in text (exit code 0) and `herdr-plugin` after `herdr` in `--json`
- [ ] 2.2 Update the `doctor` section and the JSON table in `docs/guide/cli.md` and `cli.es.md` with the new check and its id; verify both languages say the same

## 3. Desktop app

- [ ] 3.1 Pass `herdrClient` to the use case in `AppContainer.kt` without growing the file; verify the architecture tests pass with the caps untouched
- [ ] 3.2 Add the summary and fix to `EnglishInstallationTexts.kt` and `SpanishInstallationTexts.kt`, reusing `herdrPluginStatus`; verify `InstallationCheckUiTest` covers every state in both languages and that the i18n tests pass
- [ ] 3.3 Update "Check Installation…" in `docs/guide/desktop-app.md` and `desktop-app.es.md`; verify both languages say the same

## 4. Integration checks

- [ ] 4.1 Verify `./gradlew test koverVerify detekt detektBaselineCheck` passes, and the ratchet against `origin/develop`, with no cap, baseline or coverage floor loosened

## Workflow follow-up

- Run `code-review high` on the uncommitted change, fix what holds up and run the tests again.
- Archive the change, and remove its bullet from `docs/roadmap.md` and `docs/roadmap.es.md`.
- Commit, push, bring the branch up to date with `develop` and open the pull request to `develop`, without merging it.
