## 1. Regression tests

- [x] 1.1 Write tests in `TaxilaneCliTest` (`trust` and the prompt of `new`) and `ApprovalPoolLinesUiTest` with U+202E and a line break; verify they fail before the fix.
- [ ] 1.2 Add tests that `trust --json` and the approval keep the exact command, in `TaxilaneCliTest`, `PoolSlotCommandsTest` and `JsonRepositoryTrustTest`.

## 2. Escape what is shown

- [ ] 2.1 Rename `posixCommand` to `shownCommand` and make it escape; verify with `ModelSummariesTest`.
- [ ] 2.2 Move the CLI's review to `ApprovalText.kt`, escape every field there and in `CustomPoolText.kt`, and lower the cap of `TaxilaneCli.kt`; verify with a new `ApprovalTextTest` that has an invisible character in every field.
- [ ] 2.3 Escape every field of `ApprovalSubjectLines`; verify with `ApprovalPoolLinesUiTest`.

## 3. Barrier

- [ ] 3.1 Add the architecture rule; verify it with sources that break it in `ArchitectureRulesTest`, and that the repository passes.

## 4. Documentation

- [ ] 4.1 Update the CLI and configuration guides and the architecture pages, with their translations; verify with `mkdocs build --strict`.

## 5. Validate

- [ ] 5.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`; all pass.
