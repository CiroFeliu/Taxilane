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
- **Width shared by the view.** The list measures the label column once, over every state's row label in the current language with the row's text style plus a small slack, and passes it to every row as `stateLabelWidth: Dp?`, like `aliasWidth`. A null width means no label, so the flag and the width are one parameter. It is measured over every state, not only the states on screen, so the column doesn't move when a worktree changes state. Alternative discarded: a hard-coded or clamped width, which breaks with a translation or with font scaling.
- **The label yields before the name.** The list shows the label only while its width is at least the compact threshold plus the label's width and a gap, so the name cell never has less room than before this change. Below that the column is left out, and below the compact threshold `CompactBehavior.Hide` drops it as well. Alternative discarded: raising the compact threshold, which would also collapse the execution cell earlier in the views grouped by state.
- **Read once by assistive technologies.** The label's text is cleared from semantics, so the row keeps announcing the state once, from the badge's accessible name.
- **Same style as the time cell.** The label uses `bodySmall`, not the monospace data style, because it isn't data (the row's "Monospace only for data in the row" requirement).
- **Badge and label out of `WorktreeRow.kt`.** `StateBadgeCell` and `StateBadgeKind.color/onColor/icon` move to a new `ui/worktree/StateBadgeCell.kt`; the label cell, its width and the list's column widths go to `ui/worktree/StateLabelColumn.kt`. `WorktreeRow.kt` keeps one `DataCell` line per cell. It ends at 354 lines, under the default length limit, so its entry leaves `FILE_LENGTH_CAPS`.
- **Room in `WorktreeListPane.kt`.** The alias width computation and the compact threshold move to `StateLabelColumn.kt`, which pays for passing the label width to the rows.

## Risks / Trade-offs

- [The label column takes width from the name cell in medium-width windows] → it is left out until the list has room for it on top of the compact threshold. The longest Spanish label ("Carpeta no encontrada") would have raised that width, so its singular form is kept short ("Sin carpeta").
- [Coverage floors of the desktop app] → `rowLabel` and the width helper are covered by unit tests, and the visibility by a UI test of the list in both groupings.
