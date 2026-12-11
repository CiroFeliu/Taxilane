# Tasks

## 1. Make room in WorktreeRow.kt

- [ ] 1.1 Move `StateBadgeCell` and `StateBadgeKind.color/onColor/icon` from `ui/worktree/WorktreeRow.kt` to a new `ui/worktree/StateBadgeCell.kt` with no behaviour change; `./gradlew :desktopApp:test --tests '*WorktreeRow*'` and the architecture tests pass, and the cap of `WorktreeRow.kt` in `ArchitectureExceptions.kt` is lowered if it is more than 10 lines under it

## 2. Singular state texts

- [ ] 2.1 Add one singular row label per state to `Strings` with its English and Spanish lines ("Agent working"/"Con agente", "Waiting for you"/"Esperándote", "Unfinished"/"Sin terminar", "New"/"Nuevo", "Stopped"/"Parado", "Merged"/"Fusionado", "Inactive"/"Inactivo", "Folder missing"/"Sin carpeta", "Other"/"Otro"); the existing texts-complete tests pass in both languages
- [ ] 2.2 Add `StateBadgeKind.rowLabel(strings)` and a `rowLabel` field to `StateBadge`, filled by `worktreeRowModel`; a `WorktreeRowModelTest` case written first checks that a merged worktree gets "Merged" in English and "Fusionado" in Spanish while `label` stays the heading text

## 3. Label cell

- [ ] 3.1 Add the label cell to `StateBadgeCell.kt` (state color, data style, one line, ellipsis) and `stateLabelColumnWidth(strings)`, measured over every state's row label, with a unit test of the width fitting like `fitAliasColumnWidth`
- [ ] 3.2 Add `showStateLabel` to `WorktreeRow`, placing the label cell right after the badge with `CompactBehavior.Hide`; `WorktreeRowUiTest` cases check the label shown, absent when the flag is off, and absent in compact mode, with the badge's tooltip and accessible name unchanged
- [ ] 3.3 Pass `showStateLabel = !board.isGroupedByState` from `WorktreeRowFor` in `WorktreeListPane.kt` without raising its cap; a `WorktreeListPaneUiTest` case checks labels in "All worktrees" grouped by project, none when grouped by state, and that two rows with labels of different lengths start their branch at the same x

## 4. Verify

- [ ] 4.1 `./gradlew test koverVerify detekt detektBaselineCheck` passes, plus `RATCHET_BASE_REF=origin/develop ./gradlew :core:test --tests 'dev.taxilane.architecture.RatchetTest'`
- [ ] 4.2 Check the app with `taxilane headless start`: screenshots of "All worktrees" grouped by project and by state, in English and Spanish, and of a narrow window, show the label where the spec says and aligned branches

## Workflow follow-up

- `code-review high` on the uncommitted change, archive the change, check `docs/roadmap.md`/`docs/roadmap.es.md`, implementation commit and push, merge `origin/develop`, PR to `develop` with `Closes #408` and the issue to In review.
