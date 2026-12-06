# Tasks

## 1. Format-preserving settings writes

- [x] 1.1 Write failing tests in `ClaudeCodeHooksTest` for a four-space file with a one-line `permissions` block and no final newline: `replaceLegacy`, `install` of one missing event and `uninstall` change only the lines of the hooks they touch (verify: tests fail on the current code)
- [x] 1.2 Add `JsonTextPatch` in `core/src/main/kotlin/dev/taxilane/domain/usecase/` (member-wise patch, indentation and line-ending detection, full-render fallback when the text can't be scanned) with its own `JsonTextPatchTest` covering added, removed, replaced and nested members, empty and one-line objects, a missing file and the fallback (verify: `./gradlew :core:test`)
- [x] 1.3 Route `ClaudeCodeHooks` writes through `JsonTextPatch` (verify: the tests of 1.1 and the existing `ClaudeCodeHooksTest` pass)

## 2. Migration updates hooks and names the files to commit

- [x] 2.1 Write failing tests in `MigrateLegacyLeftoversUseCaseTest`: repository hooks from an older ShogunAi release read `INSTALLED` after `invoke`, and the report's `changedFiles`/`removedFiles` match the spec scenarios (files to commit, new file already in place, only user hooks); `replaceUserIntegrations` still only renames (verify: tests fail first)
- [x] 2.2 Add `changedFiles` and `removedFiles` to `LegacyMigrationReport`, fill them in `MigrateLegacyLeftoversUseCase`, and run `install` after `replaceLegacy` in `invoke` and `migrateMachine` (verify: 2.1 passes)
- [x] 2.3 Write a failing `LegacyCliTest`/`LegacyTextTest` for the new hint and the `changedFiles`/`removedFiles` JSON fields, then update `LegacyText` (verify: `./gradlew :cli:test`)
- [x] 2.4 Update the desktop notice (`LegacyLeftoversNotice`, a new `LegacyCommitHint` that picks the sentence, and template-only entries in `LegacyMigrationStrings` and its English and Spanish tables) to print the same hint, with `LegacyCommitHintTest` (verify: `./gradlew :desktopApp:test`)
- [x] 2.5 Document `changedFiles` and `removedFiles` in `docs/guide/cli.md` and `docs/guide/cli.es.md` (verify: both pages list the fields)

## 3. Validation

- [x] 3.1 Run `./gradlew test koverVerify` and fix any coverage gap (verify: build succeeds)
- [x] 3.2 Check by hand with a scratch repository: `taxilane migrate --yes` via `./gradlew :cli:run`, then `git diff .claude/settings.json` shows only hook lines and `hooks status --project` reports installed (verify: output recorded in the handoff)

## Workflow follow-up

- `code-review high`, fix findings, re-run tests.
- Archive the change, implementation commit, push, bring up to date with `develop`, PR with `--base develop --assignee CiroFeliu` and `Closes #362`, issue to In review.
