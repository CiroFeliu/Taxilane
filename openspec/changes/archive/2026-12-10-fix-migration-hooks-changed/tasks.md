# Tasks

## 1. Report only written settings

- [x] 1.1 Add a test to `core/src/test/kotlin/dev/taxilane/domain/usecase/MigrateLegacyLeftoversUseCaseTest.kt` where a repository hooks leftover is detected but the settings are already up to date when the migration runs, and the report's `changedFiles` is empty. Verify: it fails on the current code.
- [x] 1.2 In `core/src/main/kotlin/dev/taxilane/domain/usecase/MigrateLegacyLeftoversUseCase.kt`, make `replaceHooks` add the settings path only when `replaceLegacy` returned `true` or the install preview isn't empty. Verify: `./gradlew :core:test --tests '*MigrateLegacyLeftoversUseCaseTest'` passes.

## 2. Validation

- [x] 2.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`. Verify: all pass.
