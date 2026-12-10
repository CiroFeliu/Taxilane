# Tasks

## 1. Repository

- [ ] 1.1 Change `keeps the unreadable file before saving over it` in `core/src/test/kotlin/dev/taxilane/infrastructure/JsonProjectRepositoryTest.kt` to expect `save()` to throw `LocalFileUnreadable` with the file's path, and add the same for `delete()`. Verify: they fail on the current code.
- [ ] 1.2 Make `JsonProjectRepository.save()` and `delete()` throw the problem `VersionedJsonFile.update` returns. Verify: `./gradlew :core:test --tests '*JsonProjectRepositoryTest'` passes.

## 2. Desktop shell

- [ ] 2.1 Add tests to `desktopApp/src/test/kotlin/dev/taxilane/ui/shell/ShellViewModelStatesTest.kt`: remembering the fetch option and removing a project over an unreadable projects file show that problem in `fileProblems`, once, and removing doesn't crash. Verify: they fail.
- [ ] 2.2 In `ShellViewModel`, report a projects-file `LocalFileUnreadable` from `save`/`delete` after reloading the projects, keeping `FetchChoiceNotSaved` for other failures. Verify: `./gradlew :desktopApp:test --tests '*ShellViewModel*'` passes.

## 3. Validation

- [ ] 3.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` through `taxilane build run --` and the ratchet against `origin/develop`. Verify: all pass.
