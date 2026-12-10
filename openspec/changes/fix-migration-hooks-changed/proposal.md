# Proposal

Issue: #384 (https://github.com/CiroFeliu/Taxilane/issues/384)

## Why

`MigrateLegacyLeftoversUseCase.replaceHooks()` discards what `ClaudeCodeHooks.replaceLegacy(...)` and `ClaudeCodeHooks.install(...)` say they wrote, and always lists a repository's `.claude/settings.json` among the files to commit. The `legacy-name-migration` spec already says the migration never names a file it didn't change, but the report only keeps that promise because a hooks leftover is detected exactly when `replaceLegacy` will rewrite the file. If the settings are brought up to date between detection and cleanup, the report asks to commit a file that didn't change.

## What Changes

- A repository's settings file is listed in `changedFiles` only when `replaceLegacy` returned `true` or the `HooksPreview` returned by `install` isn't empty.
- New scenario in "Name the files to commit": repository hooks already up to date when the migration reaches them are not listed.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `legacy-name-migration`: "Name the files to commit" gains the scenario for repository hooks that need no change.

## Impact

- `core/src/main/kotlin/dev/taxilane/domain/usecase/MigrateLegacyLeftoversUseCase.kt` (`replaceHooks` only).
- `core/src/test/kotlin/dev/taxilane/domain/usecase/MigrateLegacyLeftoversUseCaseTest.kt` (one new test).
- No change to the CLI, the desktop app, the docs or `ClaudeCodeHooks`.
