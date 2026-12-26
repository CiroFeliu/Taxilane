## 1. Regression tests

- [x] 1.1 Write tests in `TaxilaneCliTest` (`trust` and the prompt of `new`) and `ApprovalPoolLinesUiTest` with U+202E and a line break; verify they fail before the fix.
- [x] 1.2 Add tests that `trust --json` and the approval keep the exact command, in `TaxilaneCliTest`, `PoolSlotCommandsTest` and `JsonRepositoryTrustTest`.

## 2. Escape what is shown

- [x] 2.1 Rename `posixCommand` to `shownCommand` and make it escape; verify with `ModelSummariesTest`.
- [x] 2.2 Move the CLI's review to `ApprovalText.kt`, escape every field there and in `CustomPoolText.kt`, and lower the cap of `TaxilaneCli.kt`; verify with a new `ApprovalTextTest` that has an invisible character in every field.
- [x] 2.3 Escape every field of `ApprovalSubjectLines`; verify with `ApprovalPoolLinesUiTest`.
- [x] 2.4 Escape unusual spaces in commands, the error of an unreadable declaration and the preview of the file; verify with `ModelSummariesTest`, `WorktreeErrorTest` and `ProjectSettingsViewUiTest`.

## 3. Barrier

- [x] 3.1 Add the architecture rule; verify it with sources that break it in `ArchitectureRulesTest`, and that the repository passes.

## 4. Documentation

- [x] 4.1 Update the CLI and configuration guides and the architecture pages, with their translations; verify with `mkdocs build --strict`.

## 5. Validate

- [x] 5.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`; all pass.
