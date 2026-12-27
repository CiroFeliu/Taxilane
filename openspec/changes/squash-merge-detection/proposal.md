# Proposal

## Why

A branch squash-merged into its target stops reading as merged when the target changes the same lines again, or when the conflicts of its pull request were resolved differently from the branch. Its files alone can't tell it from unmerged work, so its worktree is never offered for cleanup and has to be removed by hand. GitHub knows the answer: which commits a merged pull request had, and which commit it became.

## What Changes

- A branch also reads as merged when GitHub says a pull request holding its last commit was merged, and the commit that merge produced is in the branch's base or in the main branch.
- A branch with a commit made after the merge doesn't read as merged.
- The desktop app and `taxilane clean` ask GitHub through the GitHub CLI (`gh`), only about published branches that Git alone reads as unmerged. `taxilane status` never asks: it uses the answers already recorded.
- A positive answer is recorded in the repository's Git config, next to the branch's recorded base, so it isn't asked again and branch deletion can use it without the network.
- Without `gh`, without a session, without network, or with a remote that isn't GitHub's, everything works as today.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `worktree-cleanup`: when a branch reads as merged, and when and how GitHub is asked.

## Impact

- `core`: `GitHubClient` and `CliGitHubClient` (a new lookup), a new use case that records merged pull requests, `ReadWorktreeStatusUseCase`, `DeleteMergedBranchUseCase.kt` (`isContained`) and `TaxilaneEngine`. `CleanUpWorktreesUseCase` and `RemoveWorktreeUseCase` don't change.
- `cli`: how `taxilane clean` reads statuses, in a repository and in a multirepo folder. Its output format doesn't change.
- `desktopApp`: a lookup after each status is shown. No new text or setting.
- Docs: the CLI and desktop app guides, the domain and infrastructure pages and the roadmap, in both languages.

## Non-goals

- Showing a pull request's state, number or link, and any other part of the GitHub integration that is under exploration.
- Other hosts (GitLab, Bitbucket). The lookup is behind a port, so one can be added later.
- Asking GitHub from `taxilane status`, `taxilane remove`, Claude Code's hook, Herdr or the Orca board. They use the recorded answers.
