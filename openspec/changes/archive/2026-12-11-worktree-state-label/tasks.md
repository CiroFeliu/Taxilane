# Tasks

## 1. Make room in WorktreeRow.kt

- [x] 1.1 Move `StateBadgeCell` and `StateBadgeKind.color/onColor/icon` from `ui/worktree/WorktreeRow.kt` to a new `ui/worktree/StateBadgeCell.kt` with no behaviour change; `./gradlew :desktopApp:test --tests '*WorktreeRow*'` and the architecture tests pass, and the cap of `WorktreeRow.kt` leaves `ArchitectureExceptions.kt` once the file is under the default limit

## 2. Singular state texts

- [x] 2.1 Add one singular row label per state to `Strings` with its English and Spanish lines ("Agent working"/"Con agente", "Waiting for you"/"Esperándote", "Unfinished"/"Sin terminar", "New"/"Nuevo", "Stopped"/"Parado", "Merged"/"Fusionado", "Inactive"/"Inactivo", "Folder missing"/"Sin carpeta", "Other"/"Otro"); the existing texts-complete tests pass in both languages
- [x] 2.2 Add `StateBadgeKind.rowLabel(strings)` and a `rowLabel` field to `StateBadge`, filled by `worktreeRowModel`; a `WorktreeRowModelTest` case written first checks that a merged worktree gets "Merged" in English and "Fusionado" in Spanish while `label` stays the heading text

## 3. Label cell

- [x] 3.1 Add the label cell in `StateLabelColumn.kt` (state color, `bodySmall`, one line, ellipsis, hidden from semantics) and `stateLabelColumnWidth(strings)`, measured over every state's row label, with unit tests of the width fitting and of the width threshold
- [x] 3.2 Add `stateLabelWidth: Dp?` to `WorktreeRow`, placing the label cell right after the badge with `CompactBehavior.Hide`; `WorktreeRowUiTest` cases check the label shown, absent when the flag is off, and absent in compact mode, with the badge's tooltip and accessible name unchanged
- [x] 3.3 Measure the label width once in `WorktreeListPane.kt` (null when grouped by state or too narrow) and pass it to every row without raising its cap; `WorktreeListPaneUiTest` cases check labels in "All worktrees" grouped by project, none when grouped by state, and none in a list too narrow for them

## 4. Verify

- [x] 4.1 `./gradlew test koverVerify detekt detektBaselineCheck` passes, plus `RATCHET_BASE_REF=origin/develop ./gradlew :core:test --tests 'dev.taxilane.architecture.RatchetTest'`
- [x] 4.2 Check the app with `taxilane headless start`: screenshots of "All worktrees" grouped by project and by state, in English and Spanish, and of a narrow window, show the label where the spec says and aligned branches

## Workflow follow-up

- `code-review high` on the uncommitted change, archive the change, check `docs/roadmap.md`/`docs/roadmap.es.md`, implementation commit and push, merge `origin/develop`, PR to `develop` with `Closes #408` and the issue to In review.
