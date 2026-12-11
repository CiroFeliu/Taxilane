## ADDED Requirements

### Requirement: State label when the view isn't grouped by state
When a worktree view isn't grouped by state, each worktree row SHALL show its state's name as text on its first line, next to the state badge, in the state's color. The label SHALL use singular per-row names, separate from the plural group headings. The label SHALL sit between the badge and the execution cell, in a fixed width shared by every row of the view. When the view is grouped by state, rows SHALL NOT show it, since the group heading names it.

#### Scenario: Grouped by project
- **WHEN** "All worktrees" is grouped by project and lists a worktree with a working agent and a merged worktree
- **THEN** their rows show "Agent working" and "Merged" next to their badges, without hovering

#### Scenario: Rows with different state labels
- **WHEN** a view grouped by project lists a merged worktree and, below it, one waiting for the user
- **THEN** both rows' branch names start at the same horizontal position, whatever the length of their state labels

#### Scenario: Grouped by state
- **WHEN** "Active" is grouped by state
- **THEN** its rows show the badge without a state label, as before

#### Scenario: Single project's view
- **WHEN** the user opens a project from the sidebar, which always groups by state
- **THEN** its rows show no state label

#### Scenario: Spanish label
- **WHEN** the selected language is Spanish and a merged worktree is listed in a view grouped by project
- **THEN** its row shows "Fusionado", while the "Merged" group heading of a view grouped by state still says "Fusionados"

#### Scenario: Badge unchanged
- **WHEN** a row shows its state label
- **THEN** its badge keeps its icon and color, and its tooltip and accessible name still say the state's name

### Requirement: State label in a narrow list
When the list is too narrow to show the execution cell's labels, rows SHALL drop the state label cell and keep only the state badge, and every row of the view SHALL drop it at the same time.

#### Scenario: Narrow list grouped by project
- **WHEN** the window is narrowed below the width that fits the execution labels in a view grouped by project
- **THEN** no row shows a state label, every badge stays, and hovering a badge still says the state's name
