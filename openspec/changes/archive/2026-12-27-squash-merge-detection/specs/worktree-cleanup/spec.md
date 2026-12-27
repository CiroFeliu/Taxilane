# Spec Delta

## MODIFIED Requirements

### Requirement: Recognize squash and rebase merges
A branch SHALL read as merged into its base or into the main branch when it is an ancestor of that target, or when the target already holds its changes: merging the branch into the target would leave the target's files unchanged, as after a squash or rebase merge, or when a recorded pull request proves it (see "Recognize merged pull requests"). Any other branch SHALL NOT read as merged. The rule SHALL apply to the merged state, cleanup selection and branch deletion.

#### Scenario: Squash merge
- **WHEN** a worktree's branch was merged into `develop` with a squash commit and `develop` gained more commits since
- **THEN** the branch reads as merged into `develop`

#### Scenario: Rebase merge
- **WHEN** a worktree's branch was merged into `develop` by replaying its commits with new hashes
- **THEN** the branch reads as merged into `develop`

#### Scenario: Squash merge into the recorded base
- **WHEN** a worktree's branch was squash-merged into its recorded base `epic/redesign`
- **THEN** the branch reads as merged into `epic/redesign`

#### Scenario: Changes not in the target
- **WHEN** a branch has a commit whose changes no commit of `develop` or of its base holds
- **THEN** it doesn't read as merged

#### Scenario: Commits that cancel out
- **WHEN** a branch adds a file and removes it again, and `develop` has moved on
- **THEN** it doesn't read as merged

#### Scenario: Merge driver in the repository's attributes
- **WHEN** the repository's `.gitattributes` sets `merge=union` on a file, a branch deletes a line of it, and `develop` edited that line
- **THEN** the branch doesn't read as merged into `develop`

#### Scenario: Merged lines edited again in the target
- **WHEN** a branch was squash-merged into `develop`, a later commit of `develop` changed the same lines again, and no merged pull request is recorded for the branch
- **THEN** it doesn't read as merged, so it isn't offered for cleanup and its branch isn't deleted as merged

#### Scenario: Far behind a large target
- **WHEN** a squash-merged branch forked thousands of commits ago from a `develop` whose commits each edit a large file
- **THEN** its merged state is read in about the time of one merge of its own changes, not of one comparison per commit `develop` gained

## ADDED Requirements

### Requirement: Recognize merged pull requests
A branch SHALL also read as merged into its base or into the main branch when a merged pull request is recorded for it, the branch still points at the commit it was recorded for, and that target contains the commit the merge produced. The rule SHALL apply to the merged state, cleanup selection and branch deletion.

#### Scenario: Merged lines edited again after a pull request
- **WHEN** a branch's pull request was squash-merged into `develop`, `develop` changed the same lines again, and the merge is recorded
- **THEN** the branch reads as merged into `develop`, its clean worktree is offered for cleanup, and choosing to delete branches deletes it

#### Scenario: Conflicts resolved differently
- **WHEN** the conflicts of a branch's pull request were resolved with other content than the branch's, and the merge is recorded
- **THEN** the branch reads as merged into the target

#### Scenario: Commit made after the merge
- **WHEN** a branch with a recorded merge gets a new commit, pushed or not
- **THEN** it doesn't read as merged, its worktree isn't offered for cleanup and its branch isn't deleted as merged

#### Scenario: Commit made while the cleanup is being confirmed
- **WHEN** a branch gets a commit after its worktree was selected and before its branch is deleted
- **THEN** the branch is kept as not merged

#### Scenario: Worktree switched to other work
- **WHEN** a worktree listed on a merged branch has another commit checked out when its status is read
- **THEN** it doesn't read as merged

#### Scenario: Merge not fetched yet
- **WHEN** the pull request was merged on GitHub and the local copy of the target doesn't contain the resulting commit
- **THEN** the branch doesn't read as merged until the target is fetched

#### Scenario: Merged into another branch
- **WHEN** a branch's pull request was squash-merged into `epic/redesign`, and neither its base nor the main branch contains that commit
- **THEN** the branch doesn't read as merged

### Requirement: Accept only a pull request that holds the branch's last commit
A merged pull request SHALL be recorded for a branch only when the branch's last local commit is one of the pull request's commits, and its base or the main branch contains the commit the merge produced. Sharing the branch's name SHALL NOT be enough.

#### Scenario: Local branch ahead of its pull request
- **WHEN** a branch's pull request was merged and the local branch has a commit that was never part of it
- **THEN** no merge is recorded

#### Scenario: Pull request updated on GitHub
- **WHEN** the pull request got one more commit on GitHub before its merge, and the local branch doesn't have it
- **THEN** the merge is recorded, because the local branch's last commit is in the pull request

#### Scenario: Branch name used again
- **WHEN** an earlier pull request from a branch with the same name was merged with other commits
- **THEN** no merge is recorded

#### Scenario: Closed without merging
- **WHEN** the branch's pull request was closed without merging
- **THEN** no merge is recorded

### Requirement: Ask GitHub only about published, unmerged branches
The desktop app and `taxilane clean` SHALL ask GitHub, through the GitHub CLI, only about unlocked linked worktrees whose branch has a remote branch configured, has commits its target lacks, is behind that target and reads as unmerged. `taxilane status` SHALL NOT ask. The name asked about SHALL be the remote branch's.

#### Scenario: Branch never pushed
- **WHEN** a diverged branch has no remote branch configured
- **THEN** GitHub isn't asked about it and its name isn't sent

#### Scenario: Branch that tracks its base
- **WHEN** a branch was created tracking `origin/develop` and never pushed
- **THEN** GitHub isn't asked about `develop` nor about the branch

#### Scenario: Remote branch deleted after the merge
- **WHEN** GitHub deleted the remote branch on merging and a fetch pruned it locally
- **THEN** GitHub is still asked about the branch

#### Scenario: Status from the command line
- **WHEN** the user runs `taxilane status`, once or with `--watch`
- **THEN** GitHub isn't asked, and a branch with a recorded merge reads as merged

#### Scenario: Clean from the command line
- **WHEN** the user runs `taxilane clean`, in a repository or in a multirepo folder, and a branch's pull request was merged but isn't recorded yet
- **THEN** GitHub is asked before selecting, and the worktree is listed

### Requirement: Bound the lookups while the app refreshes
The desktop app SHALL show each status without waiting for GitHub, and update it when a merge is recorded. It SHALL ask about a branch again only when the branch, its base or the main branch points at another commit. After a failed lookup it SHALL NOT ask in that repository for 10 minutes.

#### Scenario: Refreshes with nothing new
- **WHEN** the app refreshes every 3 seconds and neither the branch nor its targets moved
- **THEN** GitHub was asked about the branch once

#### Scenario: Merge fetched
- **WHEN** the pull request is merged and the user fetches `develop`
- **THEN** the next refresh asks once more, and the worktree turns merged

#### Scenario: Slow answer
- **WHEN** GitHub takes several seconds to answer
- **THEN** the worktree's status is already shown, as unmerged, meanwhile

### Requirement: Keep working when GitHub can't be asked
When the GitHub CLI is missing or has no session, there is no network, the remote isn't on GitHub, or a lookup fails or exceeds its 10-second limit, branches SHALL read as they do from Git and the recorded merges alone, without an error. `taxilane clean` SHALL start no more lookups in that repository during that run.

#### Scenario: GitHub CLI not installed
- **WHEN** `gh` isn't installed and the user runs `taxilane clean`
- **THEN** it selects the worktrees merged according to Git, with the same output and exit code as before

#### Scenario: Offline with a recorded merge
- **WHEN** there is no network and a merge was recorded earlier
- **THEN** the branch reads as merged

#### Scenario: Offline with many branches
- **WHEN** the lookups of a repository with 20 unmerged branches run out of time
- **THEN** `taxilane clean` waits for one limit of 10 seconds, not for one per branch
