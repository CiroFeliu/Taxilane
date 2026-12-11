# Tasks

## 1. Compact execution cell

- [x] 1.1 Add failing tests in `desktopApp/src/test/kotlin/dev/taxilane/ui/worktree/CompactExecutionCellUiTest.kt` and `ActiveChangeRowUiTest.kt` for the scenarios of "State under the icon in compact rows": the state under the icon, +N, the device icon next to the agent icon, the longest state and the longest compact time fitting whole, and a wide row without a separate state. Verify: they fail on the current code.
- [x] 1.2 Add `phaseLabel` to `AgentIndicatorModel`, move the execution cell to `ExecutionCellView.kt` with its compact layout, use it from `ActiveChangeRow`, set the compact widths of `ExecutionColumn` and `TimeColumn`, and remove `WorktreeRow.kt` from the length caps. Verify: the tests of 1.1 pass.

## 2. Validation

- [x] 2.1 Check the list in the headless app at about 680 dp and at full width.
- [x] 2.2 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`. Verify: all pass.
