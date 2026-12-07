# Tasks

## 1. Regression tests first

- [x] 1.1 In each store's test file, add a test that puts a non-empty folder where the store's file goes, writes through the store's public API, and asserts no `.tmp` file is left in the folder: `JsonComposeProjectRegistry`, `JsonDerivedDataSizeStore`, `JsonOrcaWorkspaceStore`, `NioBuildTurnStore`, `NioCustomPoolLeaseStore`, `NioDesktopTurnStore`, `NioFileManager`, `NioPhysicalDeviceStores`, `NioProvisioningRecordStore`, `FileAgentSessionStore`, `RenderedNotificationImages` (which returns no image instead of failing). `NioDeviceWaitQueue`, `NioEnvironmentStateStore` and `RepositoryProvisioningFiles` read the file first, so a folder can't reproduce the bug through their API (see design). Verify: `./gradlew :core:test --tests '*<Store>Test'` fails on each new test before the migration.
- [x] 1.2 Add a `NioFileManager` test that `writeText` of a text without a trailing newline keeps it verbatim, and one with a relative path. Verify: passes before and after the migration.

## 2. Shared helper

- [x] 2.1 Add the function form `writeAtomically(target, privateFile, write)` to `AtomicWrite.kt`, make the text form call it, clean up in `finally` after any failure, and name the temporary file `.<target name>…tmp`. Verify: new `AtomicWriteTest` cases for the function form and for a non-`IOException` failure in the writing step pass, and the existing ones still pass.
- [x] 2.2 Add `moveAtomically(from, to)` to `AtomicWrite.kt`. Verify: `AtomicWriteTest` moves a folder with its contents.

## 3. Migration

- [x] 3.1 Migrate the JSON stores (`JsonComposeProjectRegistry`, `JsonDerivedDataSizeStore`, `JsonOrcaWorkspaceStore`, `NioBuildTurnStore`, `NioCustomPoolLeaseStore`, `NioDesktopTurnStore`, `NioDeviceWaitQueue`, `NioPhysicalDeviceStores`, `NioEnvironmentStateStore`, `NioProvisioningRecordStore`, `RepositoryProvisioningFiles`, `FileAgentSessionStore`, `FileAppRequestChannel`) to the text form, removing the private copies. Verify: the regression tests of 1.1 now pass, and each store's existing tests still pass.
- [x] 3.2 Migrate `NioFileManager.writeText` (verbatim, absolute path) and `RenderedNotificationImages` to the function form, and `NioUserFolderStore.move` to `moveAtomically`. Verify: their tests, including 1.1 and 1.2, pass.
- [x] 3.3 Remove the imports of `StandardCopyOption` left unused. Verify: `./gradlew :core:compileKotlin` without warnings.

## 4. Barrier

- [x] 4.1 Add the `AtomicMoves` rule to `DesignRules.kt` with its cases in `DesignRulesTest.kt` (hand-written move fails with file and line, the helper's file passes, a string literal and a test source pass). Verify: `./gradlew :core:test --tests 'dev.taxilane.architecture.DesignRulesTest'`.
- [x] 4.2 Run the rule over the repository in `RepositoryArchitectureTest`. Verify: `./gradlew :core:test --tests 'dev.taxilane.architecture.RepositoryArchitectureTest'` passes with no exception list.

## 5. Validation

- [x] 5.1 `./gradlew test koverVerify` passes, with `core` still at 100% of lines and within its missed branches.
- [x] 5.2 `./gradlew detekt detektBaselineCheck` passes with no new baseline entry, and `RATCHET_BASE_REF=origin/develop ./gradlew :core:test --tests 'dev.taxilane.architecture.RatchetTest'` passes.

## Workflow follow-up

- `code-review high` on the uncommitted change, fix what holds up, re-run 5.1 and 5.2.
- Archive the change, check the roadmap (`docs/roadmap.md` and `docs/roadmap.es.md`), implementation commit, push, bring the branch up to date with `develop`, open the pull request with base `develop` and assignee `CiroFeliu`.
