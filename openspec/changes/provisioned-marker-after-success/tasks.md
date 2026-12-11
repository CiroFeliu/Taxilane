# Tasks

## 1. Regression tests

- [ ] 1.1 Write the failing tests first: a `taxilane provision` whose record can't be written leaves the worktree unmarked; at the engine level, a checkout whose provisioning failed partway is then provisioned by the Herdr app sync; a marker that can't be written fails `taxilane provision` and rolls back `taxilane new`. Verify: they fail on the current code.

## 2. The fix

- [ ] 2.1 `applyProvisionedFiles` marks the worktree after `records.write`, with no separate catch. Verify: the tests of 1.1 pass and `WorktreeCreation.kt` stays at 400 lines.

## 3. Barrier

- [ ] 3.1 Remove the default bodies of `markProvisioned`/`isProvisioned` in `ProvisioningRecordStore`, implemented explicitly in `NONE`. Verify: compiles.
- [ ] 3.2 `ProvisioningRecordStoreContract` in `core/src/test/kotlin/dev/taxilane/contract/`, run by `NioProvisioningRecordStoreContractTest` and `FakeProvisioningRecordStoreContractTest`; the fake gets `withoutAdminFolder` and a private marked set; remove the duplicated marker tests from `NioProvisioningRecordStoreTest`. Verify: both contract tests pass.

## 4. Checks

- [ ] 4.1 `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/release/1.3.0`.
