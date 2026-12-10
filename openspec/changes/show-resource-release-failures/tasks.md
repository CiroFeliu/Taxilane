# Tasks

## 1. Keep the release's failures

- [ ] 1.1 Add failing tests to `desktopApp/src/test/kotlin/dev/taxilane/ui/worktree/ProjectWorktreesTest.kt` for the scenarios of "Show the resources a removal couldn't release": a release with failures leaves them, with the worktree's path, in `resourceReleases.failures`, and dismissing clears them; a release without failures leaves none; two removals add up. Verify: they fail on the current code.
- [ ] 1.2 Add `ResourceReleases` in `desktopApp/src/main/kotlin/dev/taxilane/ui/worktree/ResourceReleases.kt` and use it from `ProjectWorktrees.remove`. Move `CleanupOptions` to `CleanupOptions.kt` and lower the cap of `ProjectWorktrees.kt` in `ArchitectureExceptions.kt` to its new length. Verify: the tests of 1.1 pass.

## 2. Show the notice

- [ ] 2.1 Add `resourceReleaseFailed(path, detail)` to `Strings`, `EnglishStrings` and `SpanishStrings`, a `ResourceReleaseFailures` notice in `CleanupDialog.kt`, and show it in the project's group in `WorktreeListPane.kt`, counting it in `hasNotice`. Verify: a test checks the English and Spanish texts.

## 3. Validation

- [ ] 3.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`. Verify: all pass.
