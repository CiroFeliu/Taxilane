# Proposal

## Why

When the worktree list is narrower than the compact breakpoint (a Mac window at half the screen), the execution column shrinks to the agent icon and the agent's state is only in its tooltip. The second line of the cell, under the icon, is empty, so the user has to hover each row to know whether the agent is working, in background or idle.

## What Changes

- In compact rows, the execution cell shows the agent icon on its first line, with the device icon next to it when there is one, and the agent's state in short text ("working", "in background", "idle"…) on its second line, without the agent's name, followed by +N when more agents run there. The text is cut with an ellipsis when it doesn't fit.
- The compact execution column widens just enough for the longest state ("en segundo plano" in Spanish), and the compact time column narrows to what its longest compact time needs, so the name column loses as little as possible.
- Change rows in compact lists show the same state under their agent icon.
- Wide rows don't change.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `agent-indicator`: new requirement on the state shown under the icon in compact rows.

## Impact

- `desktopApp/src/main/kotlin/dev/taxilane/ui/components/AgentIndicator.kt`: the model carries the state's short text.
- A new `ExecutionCellView.kt` in `desktopApp/src/main/kotlin/dev/taxilane/ui/worktree/` with the execution cell, moved out of `WorktreeRow.kt`, which leaves the length caps.
- `ActiveChangeRow.kt` uses the same execution cell.
- The column widths in `WorktreeRow.kt`.
- The user guide's description of the narrow list (`docs/guide/desktop-app.md` and its Spanish page).
