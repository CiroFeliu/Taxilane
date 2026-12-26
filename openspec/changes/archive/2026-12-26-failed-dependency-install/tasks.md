# Tasks

## 1. Failed creations

- [x] 1.1 Write a test per provider, "a failed first install doesn't count as present", and one for a failed Node clone that can't be deleted, and verify they fail before the fix
- [x] 1.2 Settle a folder as complete only when its creation succeeded or left no folder, give Node's clone a real success check, and verify the tests of 1.1 pass
- [x] 1.3 Cover both outcomes of a failed first creation in `DependencyFoldersTest`, remove a failed `Pods` clone before its record is settled, and verify that `Pods` installed by hand after a failed clone is left alone
- [x] 1.4 Update `docs/architecture/domain.md` and `docs/guide/providers.md` with their Spanish translations, and verify each pair says the same

## 2. Checks

- [x] 2.1 Verify `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass
