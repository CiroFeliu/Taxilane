# Design

## Context

`ExecutionColumn` shrinks from 176 to 44 dp in compact rows, and `AgentIndicator` then hides its label ("Claude · working"). `ExecutionCellView` has two lines: the agent and the device, which in compact rows is already only an icon. `TimeColumn` shrinks to 96 dp, while its longest compact text ("12 meses") needs about 57 dp. The short state names already exist in the string tables (`Strings.agentPhaseName`).

## Decisions

**The state's short text in the model.** `AgentIndicatorModel` gains `phaseLabel`, built from `agentPhaseName` of the most urgent agent, next to `label`. The compact cell reads it instead of parsing the label. Alternative discarded: passing `Strings` to the cell to compute it, which would duplicate the urgency choice the model already makes.

**The compact layout lives in the cell, not in `AgentIndicator`.** `AgentIndicator` is a single row also used by the sidebar. The two-line layout belongs to the row's execution cell: line one is the compact indicator and the device icon, line two the state and +N. The state text keeps the indicator's tooltip and its click, and it is hidden from assistive technologies, which already read the state in the indicator's accessible name. Wide change rows keep the bare indicator, centered in the row as before.

**Fixed widths, checked by tests.** The compact execution column is 112 dp and the compact time column 68 dp. In Geist, the app's bundled font, "en segundo plano" measures 98 dp and "12 meses" 51 dp on every system. Tests render with the app's theme and check that both fit whole, so a longer text or a narrower column fails; with the system font instead, the measure changed between operating systems and failed on Linux. Alternative discarded: measuring the texts at runtime as the alias column does, which would make `ExecutionColumn` and `TimeColumn` composable functions shared with the list's header for a gain of a few dp.

**Room under the cap.** `WorktreeRow.kt` is at its length cap. `ExecutionCellView`, `DeviceLineView` and the device icons move to `ExecutionCellView.kt`, and the file, now under the default length limit, leaves the caps. `ActiveChangeRow` uses the same cell with no device and no focus action, as before.

## Left out

- The sidebar's compact agent marks keep showing only the icon.

## Risks

- A longer translation of a state could be cut with an ellipsis; the width test fails first, and the tooltip still names the state.
