# Tasks

## 1. Regression tests

- [x] 1.1 Write the failing tests first: a `taxilane provision` whose record can't be written leaves the worktree unmarked; at the engine level, a checkout whose provisioning failed partway is then provisioned by the Herdr app sync; a marker that can't be written fails `taxilane provision` and rolls back `taxilane new`. Verify: they fail on the current code.

## 2. The fix

- [x] 2.1 `applyProvisionedFiles` marks the worktree first without ignoring a failure; `ProvisionWorktreeUseCase` clears the marker it wrote when a step before the post-creation commands fails or is cancelled; `NioProvisioningRecordStore` marks idempotently. Verify: the tests of 1.1 pass, plus an environment failure or a cancellation leaves no marker, a failing post-creation command keeps it, and a failed re-provisioning keeps an earlier marker; `WorktreeCreation.kt` stays at 400 lines.

## 3. Barrier

- [x] 3.1 Add `clearProvisioned` and remove the default bodies of `markProvisioned`/`isProvisioned` in `ProvisioningRecordStore`, implemented explicitly in `NONE`. Verify: compiles.
- [x] 3.2 `ProvisioningRecordStoreContract` in `core/src/test/kotlin/dev/taxilane/contract/`, run by `NioProvisioningRecordStoreContractTest` and `FakeProvisioningRecordStoreContractTest`; the fake gets `withoutAdminFolder` and a private marked set; remove the duplicated marker tests from `NioProvisioningRecordStoreTest`. Verify: both contract tests pass.

## 4. Checks

- [x] 4.1 `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/release/1.3.0`.
