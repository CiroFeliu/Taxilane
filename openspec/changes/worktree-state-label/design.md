# Design

## Context

The motivation is in proposal.md, the behaviour in `specs/worktree-row/spec.md`.

- `WorktreeRow` draws its cells through the shared `DataRow` with `ColumnSpec`s. A `ColumnSpec` supports `CompactBehavior.Hide`, which drops a cell for every row of the view when the list is narrow.
- `WorktreeRowModel.badge` is a `StateBadge(kind, label)`. Its `label` comes from `StateBadgeKind.label(strings)`, which reuses the group-heading texts (`groupMerged`…). That reuse is right for the tooltip in English, but not in Spanish, where the headings are plural.
- `listItems(board)` picks one of three layouts: by change, by state or by project. Only the state layout has headings that name the state.
- `WorktreeRow.kt` is at its length cap (409 of 409). `WorktreeListPane.kt` is one line under its cap (827 of 828).

## Goals / Non-Goals

**Goals:**
- Show the label only where no heading names the state, with a fixed-width cell so branch names stay aligned.
- Stay within the length caps without raising any.

**Non-Goals:**
- Changing states, their grouping, the badge, or the change rows (`ActiveChangeRow`), which appear only in the "Active" view grouped by state.
- Changing the tooltip's or the accessible name's texts.

## Decisions

- **Singular texts of their own.** Add a `stateLabel` per state to `Strings` (for example `stateLabelMerged`, "Merged" / "Fusionado"), mapped in a new `StateBadgeKind.rowLabel(strings)`, and carry it in `StateBadge` as a `rowLabel` field. The tooltip and the accessible name keep the heading text. Alternative discarded: reusing the heading texts in the row, which would read "Fusionados" on a single worktree.
- **Visibility decided by the list, not the row.** `WorktreeRow` gets a `showStateLabel: Boolean` parameter, like `showExecution`. The list passes `!board.isGroupedByState` to every row it draws. Alternative discarded: putting the flag in `WorktreeRowModel`, which describes a worktree, not the view.
- **Width shared by the view.** The label column's width is measured from the longest label in the current language with the row's text style, plus a small slack, through a `stateLabelColumnWidth(strings)` helper that follows `aliasColumnWidth`. It is measured over every state, not only the states on screen, so the column doesn't move when a worktree changes state. Its `ColumnSpec` uses `CompactBehavior.Hide`. Alternative discarded: a hard-coded width, which breaks with a translation or with font scaling.
- **Badge and label in the same file, out of `WorktreeRow.kt`.** `StateBadgeCell`, the label cell, and `StateBadgeKind.color/onColor/icon` move to a new `ui/worktree/StateBadgeCell.kt`. `WorktreeRow.kt` keeps one `DataCell` line per cell. Its cap is lowered to its new length if it ends up more than 10 lines under it.
- **No new pass-through lines in `WorktreeListPane.kt`.** `WorktreeRowFor` computes `showStateLabel` from the `board` it already receives, so its four call sites don't change.

## Risks / Trade-offs

- [The label column takes width from the name cell in medium-width windows] → it is hidden together with the execution labels in the narrow list. The longest Spanish label ("Carpeta no encontrada") is the one at risk, so its singular form is kept short ("Sin carpeta").
- [`WorktreeListPane.kt` has a single line of headroom] → the flag is computed inside `WorktreeRowFor`. If it still doesn't fit, a list helper moves out to its own file in the same change.
- [Coverage floors of the desktop app] → `rowLabel` and the width helper are covered by unit tests, and the visibility by a UI test of the list in both groupings.
