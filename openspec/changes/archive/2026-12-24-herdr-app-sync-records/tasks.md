# Tasks

## 1. Regression tests

- [x] 1.1 Write the tests for an interrupted provisioning completed by the next sync, a cancelled creation that leaves no mark, and a removal during a check that keeps its branch, and verify the three fail before the fix

## 2. Interrupted provisioning (#476)

- [x] 2.1 Give `ProvisioningRecordStore` the two-state mark with its owner, in the real store and the fake, and verify the contract battery passes on both, with the scenario "a mark whose owner is gone doesn't count as provisioned"
- [x] 2.2 Verify with a test that an empty mark from an earlier version, and one with unreadable content, count as provisioned
- [x] 2.3 Settle the mark in creation and provisioning through one helper, and verify the tests for success, failure, cancellation and a failed post-creation command
- [x] 2.4 Keep in the sync's pending list a checkout another process is provisioning, and verify it with a test
- [x] 2.5 Create again a dependency folder whose creation was interrupted, for Node, Python and CocoaPods, and verify each with a test that fails without it

## 3. Removals during a check (#479)

- [x] 3.1 Record any removal inside the watched folder and keep those recorded during a check, and verify the regression test passes
- [x] 3.2 Report a removal that can't be recorded in the desktop app's log and on the command line, and verify it with a test

## 4. Barrier

- [x] 4.1 Add the rule against discarded `runSuspendCatching` results in `domain/usecase` with its tests, its exception list and its ratchet, and verify it fails on the old `beforeRemoving`

## 5. Documentation and checks

- [x] 5.1 Update `docs/architecture/domain.md` and `overview.md` with their Spanish translations
- [x] 5.2 Verify `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass
