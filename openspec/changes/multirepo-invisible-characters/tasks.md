## 1. One definition of invisible character

- [ ] 1.1 Write failing tests in `PrintableTextTest` for the variation selectors, U+3164, U+115F, U+FFA0, U+034F and U+2800, and for U+FE0F after a text emoji (also outside the basic plane), in a keycap, after a letter, after a digit and at the start; verify they fail before the fix.
- [ ] 1.2 Add `invisibleCharacters` and `hasInvisibleCharacters`, and build `printable` and `printableLines` on them; verify with `PrintableTextTest`.
- [ ] 1.3 Replace `hasUnsafePathCharacters` and `hasHiddenCharacters`, and say "control or invisible characters" in the errors and in the app's field texts; verify with `ResolveMultirepoUseCaseTest`, `WorktreeEnvironmentTest` and the pools' tests, with an added character in each.

## 2. Errors and shared texts in core

- [ ] 2.1 Write a failing test that builds every `WorktreeError` carrying a multirepo's path with an invisible character, and one that checks that the line breaks of `GitCommandFailed` stay; then escape the values in `WorktreeError.kt` within its cap.
- [ ] 2.2 Add `shownName` to `Multirepo` and `UnavailableMultirepo`; verify with their tests.
- [ ] 2.3 Escape the names and paths of `GroupContext`; verify with failing tests in `GroupContextTest` first.
- [ ] 2.4 Add `MultirepoCheck.printable()` and use it in `InstallationReportText`; verify with a failing test first.
- [ ] 2.5 Make `Redactor` hide the escaped form of the known paths; verify with a test of `DiagnosticReport` that has an invisible character in the multirepo's folder.

## 3. CLI

- [ ] 3.1 Write failing tests in the CLI for each place: `multirepo show`, `init`, `add-repo`, `delete` and `env list`, `new` without default repositories, `open` of the multirepo and of an unknown group, `app`, an invalid shared declaration in `env` and in the session's context, and the legacy migration.
- [ ] 3.2 Escape them in `TaxilaneCli.kt` without going over its cap, `UnresolvedReasonText.kt`, `AppTargets.kt` and `LegacyText.kt`; verify that the tests pass and that the JSON output keeps the exact values.

## 4. Desktop app

- [ ] 4.1 Write failing tests for the sidebar and its tooltip, the unavailable view, the remove and delete dialogs, the multirepo view's title, the group rows, the settings, "Add multirepo" and the workspace notice of the project settings.
- [ ] 4.2 Escape them with `shownName` and `printable`; verify that the editable fields keep the real value.
- [ ] 4.3 Escape the values in the error, installation and migration texts in both languages; verify with their tests.

## 5. Barriers

- [ ] 5.1 Use `invisibleCharacters` in the rule for the sources, and add the two rules of the design; verify each with a source that breaks it in `ArchitectureRulesTest`, and that the repository passes.

## 6. Documentation

- [ ] 6.1 Update `docs/guide/multirepo.md`, `docs/guide/configuration.md`, `docs/architecture/overview.md` and `docs/architecture/infrastructure.md` with their translations; verify with `mkdocs build --strict`.

## 7. Validate

- [ ] 7.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`; all pass.
- [ ] 7.2 Run the CLI on a temporary multirepo whose folder has U+3164 and U+202E in its name, with its own Taxilane folder, and check `show`, `list`, `doctor` and an error.

## Workflow follow-up

- `code-review high` on the uncommitted change, fix what holds up, re-run the tests.
- Archive the change, then commit and push.
- Update with `develop`, then open the pull request against `develop` with `Closes #492`, assigned to CiroFeliu, and move #492 to In review.
