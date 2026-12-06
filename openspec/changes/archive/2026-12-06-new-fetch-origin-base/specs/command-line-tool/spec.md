# Spec Delta

## ADDED Requirements

### Requirement: Start from origin after a fetch on the command line
After `taxilane new <id> --fetch` fetches, when the start ref (`--from`, or the working directory's `HEAD`) is a local branch `B` and `origin/B` exists, the new branch SHALL start at `origin/B` when `B` is behind it, and at the local `B` when `B` has commits `origin/B` lacks, saying on standard error which one it used and why. Other start refs, and `taxilane new` without `--fetch`, SHALL keep starting at the ref's own commit.

#### Scenario: Local branch behind origin
- **WHEN** the working directory is on `develop`, the fetch brings commits to `origin/develop` that `develop` lacks, and the user runs `taxilane new TASK-123 --fetch`
- **THEN** the new branch starts at `origin/develop`, standard error says `develop` is behind `origin/develop` and the branch starts from `origin/develop`, and its recorded base branch is `develop`

#### Scenario: Local branch named with --from behind origin
- **WHEN** `develop` is behind `origin/develop` after the fetch and the user runs `taxilane new TASK-123 --from develop --fetch`
- **THEN** the new branch starts at `origin/develop`

#### Scenario: Local branch ahead of origin
- **WHEN** `develop` has commits `origin/develop` lacks and `origin/develop` has none that `develop` lacks, and the user runs `taxilane new TASK-123 --fetch` on `develop`
- **THEN** the new branch starts at the local `develop`, and standard error says `develop` has commits not on `origin/develop` and the branch starts from the local `develop`

#### Scenario: Local branch diverged from origin
- **WHEN** `develop` and `origin/develop` each have commits the other lacks, and the user runs `taxilane new TASK-123 --fetch` on `develop`
- **THEN** the new branch starts at the local `develop`, and standard error warns that `develop` has diverged from `origin/develop` and the new branch lacks `origin/develop`'s new commits

#### Scenario: Local branch equal to origin
- **WHEN** `develop` and `origin/develop` point at the same commit after the fetch
- **THEN** the new branch starts at that commit and no note about `origin` is printed

#### Scenario: Start ref that isn't a local branch with an origin counterpart
- **WHEN** the start ref is a tag, a commit, a detached `HEAD`, or a local branch with no `origin/<branch>`, and the user runs `taxilane new TASK-123 --fetch`
- **THEN** the new branch starts at that ref's commit, as without `--fetch`

#### Scenario: Without fetch
- **WHEN** `develop` is behind `origin/develop` and the user runs `taxilane new TASK-123` on `develop` without `--fetch`
- **THEN** the new branch starts at the local `develop`
