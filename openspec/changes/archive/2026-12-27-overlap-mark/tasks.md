# Tasks

## 1. The comparison leaves the index alone

- [x] 1.1 In the real Git tests, touch a tracked file without changing it and check that the index keeps its content and date; see it fail
- [x] 1.2 Pass `-c diff.autoRefreshIndex=false` to the `git diff` of `ReadWorktreeOverlapUseCase`, read `--numstat` so a file touched without changes doesn't count, and update the tests that match the command
- [x] 1.3 A worktree whose commands can't start is skipped instead of failing the whole read

## 2. What each worktree shares (core)

- [x] 2.1 Tests of `WorktreeOverlap.sharedByWorktree()`: one pair, three worktrees with different answers, can't tell, detached, order, nothing shared
- [x] 2.2 `SharedWithWorktree` and `sharedByWorktree()` in a file of their own

## 3. When the app reads it

- [x] 3.1 Tests with a fake clock: first read, idle project, continuous changes, change during a read, slow read, several projects in order, reload, busy or hidden project, failed read, and a slow read that doesn't delay the agent check
- [x] 3.2 `ProjectOverlaps` and `OverlapReads`
- [x] 3.3 Move `ProvisioningUseCases` out of `AppContainer.kt`, wire `readOverlap` and lower the cap
- [x] 3.4 Mark as stale in `ProjectWorktrees.readStatuses` and on "Reload"
- [x] 3.5 Move `folderName` and `displayName` out of `WorktreeBoard.kt` and call `OverlapReads` at the start of its check
- [x] 3.6 End the read in progress before removing, cleaning up and quitting

## 4. Mark in the row

- [x] 4.1 Model tests: shared, conflict, can't tell, one or several worktrees, nothing shared
- [x] 4.2 UI tests: icon and accessible name of each form, same position across rows, narrow list with a long count
- [x] 4.3 `OverlapMark.kt`, its place in the Git cell and the hook in `WorktreeListPane`
- [x] 4.4 `OverlapStrings` in English and Spanish

## 5. Shared files in the detail

- [x] 5.1 Model and UI tests: grouping and order, reasons, more than ten files, collapsed summary, failed read, worktree not compared, missing folder
- [x] 5.2 `inspector/SharedFiles.kt` and its place in `StatusSection`

## 6. Docs

- [x] 6.1 `guide/desktop-app` (the mark, the list and how fresh they are) and the cadence notes of `guide/providers`, in both languages
- [x] 6.2 `architecture/ui` and `architecture/domain`, in both languages

## 7. Validation

- [x] 7.1 `./gradlew test koverVerify`, `./gradlew detekt detektBaselineCheck` and `RatchetTest` against `origin/develop`, through `taxilane build run`
- [x] 7.2 In the hidden app (`taxilane headless start`), with a scratch repository: both marks, their tooltips, the detail in both languages and themes, and the narrow list
- [x] 7.3 With that app idle, check that no overlap read repeats and that the index files keep their dates
- [x] 7.4 `code-review high` on the uncommitted change, and fix what holds up
- [x] 7.5 Archive the change and remove the completed section "Parallel changes that don't collide" from the roadmap, in both languages
