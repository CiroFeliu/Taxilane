# Tasks

## 1. Repository

- [x] 1.1 Change `keeps the unreadable file before saving over it` in `core/src/test/kotlin/dev/taxilane/infrastructure/JsonProjectRepositoryTest.kt` to expect `save()` to throw `ProjectsFileReplaced` with the file's path, add the same for `delete()`, and test the error's message in `WorktreeErrorTest`. Verify: they fail on the current code.
- [x] 1.2 Add `core/src/main/kotlin/dev/taxilane/domain/model/ProjectsFileReplaced.kt` and make `JsonProjectRepository.save()` and `delete()` throw it when `VersionedJsonFile.update` returns a problem. Verify: `./gradlew :core:test --tests '*JsonProjectRepositoryTest' --tests '*WorktreeErrorTest'` passes.

## 2. Desktop app

- [x] 2.1 Add `ReportingProjectRepositoryTest` (a replaced file is absorbed and kept until acknowledged, other failures pass through), a `ShellViewModelStatesTest` case (the problem is shown once after a save, recent projects aren't pruned, dismissing acknowledges it) and `ProjectsFileReplaced` in `StringsTest`'s lists. Verify: they fail.
- [x] 2.2 Add `desktopApp/src/main/kotlin/dev/taxilane/ui/shell/ReportingProjectRepository.kt`, wire it in `AppContainer.kt` and `ShellViewModelFactory.kt`, read it in `ShellViewModel.loadProjects()`, and add the English and Spanish texts and the technical details. Verify: `./gradlew :desktopApp:test --tests '*ShellViewModel*' --tests '*ReportingProjectRepositoryTest' --tests '*StringsTest'` passes.

## 3. Docs and validation

- [x] 3.1 Describe the behaviour in `docs/architecture/infrastructure.md` and `ui.md` and their Spanish translations.
- [x] 3.2 Run `./gradlew test koverVerify detekt detektBaselineCheck` through `taxilane build run --` and the ratchet against `origin/develop`. Verify: all pass.
