# Spec Delta

## ADDED Requirements

### Requirement: Start from origin after a fetch in the desktop app
When "Fetch from origin first" is on and the start point is a local branch `B` (or, without one, the base repository's `HEAD` on `B`) and `origin/B` exists after the fetch, the new branch SHALL start at `origin/B` when `B` is behind it, and at the local `B` when `B` has commits `origin/B` lacks.

#### Scenario: Local start branch behind origin
- **WHEN** the option is on, the start point is the local `develop` and the fetch brings commits to `origin/develop` that `develop` lacks
- **THEN** the new branch starts at `origin/develop`

#### Scenario: Local start branch with unpushed commits
- **WHEN** the option is on, the start point is the local `develop` and `develop` has commits `origin/develop` lacks
- **THEN** the new branch starts at the local `develop`

#### Scenario: Option off
- **WHEN** the option is off and the start point is the local `develop`, behind `origin/develop`
- **THEN** the new branch starts at the local `develop`
