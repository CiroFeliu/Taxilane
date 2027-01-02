# worktree-cleanup Specification

## Purpose
Lets the user remove stale worktrees of a project in one action (merged and clean, or whose folder no longer exists) while protecting worktrees that are locked or still have work in them.

## Requirements

### Requirement: Flag locked and missing worktrees
The system SHALL show in the worktree list which worktrees are locked and which ones have a folder that no longer exists, as reported by Git. A missing worktree SHALL be labeled as such instead of showing its status as unavailable.

#### Scenario: Locked worktree
- **WHEN** Git reports a worktree as locked, for example because an agent session is working in it
- **THEN** its row shows a "locked" label

#### Scenario: Missing folder
- **WHEN** Git reports a worktree as prunable because its folder no longer exists
- **THEN** its row shows a "folder missing" label instead of "status unavailable"

### Requirement: Select worktrees to clean up
The system SHALL consider for cleanup every non-main worktree that is merged into its base or into the main branch, including by a squash or rebase merge, and has no uncommitted changes, plus every worktree whose folder is missing. Locked worktrees, the main worktree, worktrees with uncommitted changes, and worktrees whose status isn't loaded SHALL never be selected.

#### Scenario: Merged and clean worktree
- **WHEN** a non-main, unlocked worktree is merged into the main branch and has no uncommitted changes
- **THEN** it is selected for cleanup

#### Scenario: Squash-merged and clean worktree
- **WHEN** a non-main, unlocked worktree's branch was squash-merged into the main branch and it has no uncommitted changes
- **THEN** it is selected for cleanup

#### Scenario: Merged worktree with uncommitted changes
- **WHEN** a merged worktree has uncommitted changes
- **THEN** it is not selected for cleanup

#### Scenario: Locked worktree
- **WHEN** a merged and clean worktree is locked
- **THEN** it is not selected for cleanup

#### Scenario: Worktree still loading or unmerged
- **WHEN** a worktree's status is still loading, unavailable, or not merged
- **THEN** it is not selected for cleanup

#### Scenario: Missing folder
- **WHEN** a worktree's folder is missing and it isn't locked
- **THEN** it is selected for cleanup

#### Scenario: Merged into its recorded base
- **WHEN** a clean, unlocked worktree's branch is merged into its recorded base `epic/redesign`, which isn't merged into the main branch
- **THEN** it is selected for cleanup

### Requirement: Confirm before cleaning up
The view's header SHALL offer "Clean up N" for the shown projects, only when something in them can be cleaned up, and each project group's header a "Clean up" for its project. Each SHALL be enabled only when its scope has a cleanup candidate and no cleanup runs, saying why in a tooltip otherwise. Activating it SHALL show a confirmation listing the candidates by project, with an unchecked option to also delete their local branches. No Git command SHALL run until the user confirms.

#### Scenario: Nothing to clean up
- **WHEN** no worktree in a project group's scope is selected for cleanup
- **THEN** that group's "Clean up" action is disabled and its tooltip says why, and the view's header shows no "Clean up N" button

#### Scenario: Confirmation dialog
- **WHEN** the user activates "Clean up 2" in the header of "All worktrees" with candidates in `api` and `main-repo`
- **THEN** a dialog lists the candidates under an `api` heading and a `main-repo` heading, with an unchecked "also delete their local branches" option, and nothing is removed until the user confirms

#### Scenario: User cancels
- **WHEN** the user cancels the cleanup dialog
- **THEN** no Git command runs and the list is unchanged

#### Scenario: One project from its group
- **WHEN** the user activates "Clean up" on the `api` group's header
- **THEN** the dialog only lists `api`'s candidates

### Requirement: Clean up the selected worktrees
On confirmation, the system SHALL remove each selected worktree whose folder exists without forcing, and prune the records of missing ones. When branch deletion was chosen, a worktree's branch SHALL be deleted only if it is still merged into its base or into the main branch at that moment, including by a squash or rebase merge. One failure SHALL NOT stop the rest. The screen SHALL then report the outcome and reload the list.

#### Scenario: All worktrees removed
- **WHEN** the user confirms and every selected worktree is removed
- **THEN** the screen reports how many worktrees were removed and reloads the list

#### Scenario: Missing folders are pruned
- **WHEN** at least one selected worktree has a missing folder
- **THEN** the cleanup prunes Git's worktree records so those entries disappear from the list

#### Scenario: Branches deleted
- **WHEN** the user chose to delete branches and a removed worktree's branch is contained in the main branch
- **THEN** that local branch is deleted, even if the base repository's checked-out branch doesn't contain it

#### Scenario: Squash-merged branch deleted
- **WHEN** the user chose to delete branches and a removed worktree's branch was squash-merged into the main branch
- **THEN** that local branch is deleted

#### Scenario: Branch no longer merged
- **WHEN** the user chose to delete branches but a branch is no longer merged into the main branch when the cleanup runs
- **THEN** its worktree is removed, the branch is kept, and the report lists it as kept

#### Scenario: One removal fails
- **WHEN** removing one of the selected worktrees fails, for example because it gained uncommitted changes in the meantime
- **THEN** the other worktrees are still removed, and the report lists the failed one with Git's error

#### Scenario: Cleanup in progress
- **WHEN** the cleanup is running
- **THEN** the dialog shows a progress indicator and its actions are disabled until it finishes

#### Scenario: Branch contained in its recorded base
- **WHEN** the user chose to delete branches and a removed worktree's branch is contained in its recorded base `epic/redesign` but not in the main branch
- **THEN** that local branch is deleted

### Requirement: Stop the Gradle daemons of removed worktrees
When the repository declares the Gradle provider, the cleanup dialog SHALL offer an option, checked by default, to also stop the idle Gradle daemons whose last build was in one of the worktrees it removes. Stopping follows the Gradle provider's rules for idle daemons, runs after the removals, and a daemon that can't be stopped SHALL NOT turn the cleanup into a failure.

#### Scenario: Option shown
- **WHEN** the repository declares the Gradle provider and the user activates "Clean up"
- **THEN** the dialog shows a checked "also stop their idle Gradle daemons" option

#### Scenario: Repository without the provider
- **WHEN** the repository doesn't declare the Gradle provider
- **THEN** the dialog doesn't show the option and no daemon is stopped

#### Scenario: Daemons stopped
- **WHEN** the option is checked and an idle Gradle daemon's last build was in a removed worktree
- **THEN** that daemon is stopped and the report says how many daemons were stopped

#### Scenario: Daemon of a kept worktree
- **WHEN** an idle Gradle daemon's last build was in a worktree that isn't removed, or whose removal failed
- **THEN** that daemon isn't stopped

#### Scenario: Busy daemon
- **WHEN** a daemon of a removed worktree is busy when the cleanup runs
- **THEN** it isn't stopped, the worktrees are still reported as removed, and the report says the daemon was kept

### Requirement: Stop the emulators of removed worktrees
When the repository declares the emulator provider, the cleanup dialog SHALL offer an option, checked by default, to also stop the running emulators of the worktrees it removes. Stopping runs after the removals, and an emulator that can't be stopped SHALL NOT turn the cleanup into a failure.

#### Scenario: Option shown
- **WHEN** the repository declares the emulator provider and the user activates "Clean up"
- **THEN** the dialog shows a checked "also stop their emulators" option

#### Scenario: Emulator stopped
- **WHEN** the option is checked and a removed worktree's emulator is running
- **THEN** it's stopped and the report says how many emulators were stopped

#### Scenario: Repository without the provider
- **WHEN** the repository doesn't declare the emulator provider
- **THEN** the dialog doesn't show the option

### Requirement: Delete the simulators of removed worktrees
When the repository declares the iOS simulator provider, the cleanup dialog SHALL offer an option, checked by default, to also delete the simulators of the worktrees it removes and the orphaned Taxilane simulators, listing the orphans. Deleting runs after the removals, and a simulator that can't be deleted SHALL NOT turn the cleanup into a failure.

#### Scenario: Option shown
- **WHEN** the repository declares the provider and the user activates "Clean up"
- **THEN** the dialog shows a checked "also delete their iOS simulators" option, with any orphaned simulators listed

#### Scenario: Simulators deleted
- **WHEN** the option is checked and a removed worktree had a simulator
- **THEN** the simulator is deleted and the report says how many were deleted

#### Scenario: Cleanup without candidates but with orphans
- **WHEN** no worktree qualifies for cleanup but orphaned Taxilane simulators exist
- **THEN** "Clean up" is enabled and the dialog offers to delete the orphans

### Requirement: Delete orphaned DerivedData when cleaning up
When the repository declares the Xcode provider, the cleanup dialog SHALL offer an option, checked by default, to also delete orphaned DerivedData, with the number and size of the orphans already found. Orphans SHALL be looked for again after the removals, so the folders of the removed worktrees are included, and a folder that can't be deleted SHALL NOT turn the cleanup into a failure.

#### Scenario: Option shown
- **WHEN** the repository declares the Xcode provider and the user activates "Clean up"
- **THEN** the dialog shows a checked "also delete orphaned Xcode DerivedData" option

#### Scenario: Removed worktree's DerivedData
- **WHEN** the option is checked and a removed worktree had DerivedData
- **THEN** that folder is deleted after the removal and the report includes the space freed

#### Scenario: Cleanup without candidates but with orphans
- **WHEN** no worktree qualifies for cleanup but orphaned DerivedData exists
- **THEN** "Clean up" is enabled and the dialog offers to delete the orphans

#### Scenario: Repository without the provider
- **WHEN** the repository doesn't declare the Xcode provider
- **THEN** the dialog doesn't show the option and no DerivedData is deleted

### Requirement: Provider options state their scope
The cleanup dialog's options to stop Gradle daemons, stop emulators and delete simulators SHALL say that they only affect the worktrees being removed, so the user doesn't expect the emulators, simulators or daemons of kept worktrees to be touched. The simulator option SHALL also say that it deletes orphaned Taxilane simulators.

#### Scenario: Emulator option wording
- **WHEN** the dialog shows the emulator option
- **THEN** its label says it stops the emulators of the worktrees being removed

#### Scenario: Gradle option wording
- **WHEN** the dialog shows the Gradle daemon option
- **THEN** its label says it stops the idle daemons of the worktrees being removed

#### Scenario: Simulator option wording
- **WHEN** the dialog shows the simulator option
- **THEN** its label says it deletes the simulators of the worktrees being removed and the orphaned Taxilane simulators

### Requirement: Provider options follow the projects in scope
The cleanup dialog SHALL show each provider option (stop Gradle daemons, stop emulators, delete simulators, delete DerivedData) when at least one project in its scope declares that provider, and SHALL apply it only to the worktrees of projects that declare it.

#### Scenario: Mixed projects
- **WHEN** the cleanup covers `api`, which declares the Gradle provider, and `web`, which doesn't
- **THEN** the dialog offers stopping Gradle daemons, and only daemons of `api`'s removed worktrees are stopped

### Requirement: Clean up from the merged group
When a worktree view is grouped by state, the "Merged" group's header SHALL offer "Clean up", covering the cleanup candidates of the projects in the view, with the same confirmation as the view's "Clean up".

#### Scenario: Clean up merged worktrees
- **WHEN** "All worktrees" is grouped by state and the user activates "Clean up" on the "Merged" group
- **THEN** the cleanup confirmation lists the candidates grouped by project, as the view's "Clean up" does

### Requirement: Keep worktrees with a running agent
Cleanup SHALL never select or remove a worktree where an agent is running, from the desktop app or from `taxilane clean`, and SHALL say which worktrees were kept for that reason. When processes can't be inspected on the platform, cleanup SHALL say that running agents couldn't be checked.

#### Scenario: Agent started on a fresh worktree
- **WHEN** a worktree with no commits of its own qualifies as merged and Claude is running in it
- **THEN** it isn't selected or removed, and cleanup says it was kept because an agent is running

#### Scenario: Command line
- **WHEN** the user runs `taxilane clean --yes` and an agent runs in one of the qualifying worktrees
- **THEN** the other worktrees are removed and that one is listed as kept, with the agent's name

### Requirement: Take down the Compose projects of removed worktrees
When the repository declares the Docker Compose provider, the cleanup dialog SHALL offer an option, checked by default, to also take down the Compose projects of the worktrees it removes and remove the networks and built images they leave, and a second option, unchecked by default and available only with the first, to remove their volumes too. They run after the removals, and a project or resource that can't be removed SHALL NOT turn the cleanup into a failure.

#### Scenario: Option shown
- **WHEN** the repository declares the Docker Compose provider and the user activates "Clean up"
- **THEN** the dialog shows a checked "also take down their Compose projects" option and an unchecked "also remove their volumes" option

#### Scenario: Repository without the provider
- **WHEN** the repository doesn't declare the provider
- **THEN** the dialog doesn't show the options and Docker isn't run

#### Scenario: Projects taken down
- **WHEN** the first option is checked and a removed worktree had a Compose project with a built image and a volume
- **THEN** that project is taken down, its image is removed, its volume is kept and the report says how many projects were taken down and resources removed

#### Scenario: Volumes removed
- **WHEN** both options are checked
- **THEN** the volumes of the removed worktrees' projects are removed too

#### Scenario: Volumes option depends on the first
- **WHEN** the user unchecks "also take down their Compose projects"
- **THEN** "also remove their volumes" is unchecked and disabled

#### Scenario: Docker unavailable
- **WHEN** Docker isn't reachable when the cleanup runs
- **THEN** the worktrees are still reported as removed and the report says the projects were kept

### Requirement: Finish a half-removed worktree
When Git has already unregistered a worktree but its folder is still on disk, whether because a removal was interrupted by a locked folder or the folder was left behind, removing that worktree, by any removal path including "Clean up", SHALL prune Git's records and delete the leftover folder, and report the worktree as removed. A leftover folder SHALL NOT be deleted when it is the base repository or contains a `.git` folder of its own.

#### Scenario: Retry after a failed removal
- **WHEN** Git unregistered a worktree but couldn't delete its folder, and the user removes it again after the lock is gone
- **THEN** the leftover folder is deleted and the removal succeeds instead of failing with "not a working tree"

#### Scenario: Folder already gone
- **WHEN** a removal targets a path Git no longer lists and whose folder doesn't exist
- **THEN** the removal succeeds without error

#### Scenario: Folder is a repository
- **WHEN** a removal targets a path Git doesn't list as a worktree but that is the base repository or holds its own `.git` folder
- **THEN** nothing is deleted and the removal fails

### Requirement: Report a worktree folder in use
When the worktree's folder can't be deleted because a process is using it, and closing its Herdr workspace and panes (when there are any) didn't free it, the removal SHALL fail with an error that names the folder and says a program is using it, instead of Git's raw output. If Git had already unregistered the worktree, the error SHALL say so. In "Clean up", that worktree SHALL be reported as failed with this error and the rest SHALL still be removed.

#### Scenario: Still locked after closing Herdr
- **WHEN** the folder is still locked after the Herdr workspace was closed and the removal retried
- **THEN** the removal fails with the folder-in-use error and a later removal can finish it

#### Scenario: Cleanup with one locked folder
- **WHEN** "Clean up" removes three worktrees and the folder of one is used by another program
- **THEN** the other two are removed and the report lists the third with the folder-in-use error

### Requirement: Finish a removal blocked by a long path
When Git fails to remove a worktree because a path inside it is too long, the removal, by any removal path including "Clean up", SHALL delete the leftover folder itself, prune Git's records and report the worktree as removed. The folder SHALL NOT be deleted when it is the base repository or contains a `.git` folder of its own; then, or when deleting it fails, the removal SHALL fail.

#### Scenario: Path too long for Git
- **WHEN** removing a worktree fails with Git's "Filename too long" error
- **THEN** the worktree's folder is deleted, Git's records are pruned and the removal succeeds

#### Scenario: Cleanup with a deep build folder
- **WHEN** "Clean up" removes three worktrees and Git can't delete a too-long path in one of them
- **THEN** all three are reported as removed and the report lists no failure

#### Scenario: Folder is a repository
- **WHEN** Git fails with "Filename too long" for a path that is the base repository or holds its own `.git` folder
- **THEN** nothing is deleted and the removal fails with Git's error

#### Scenario: Folder can't be deleted either
- **WHEN** Git fails with "Filename too long" and deleting the leftover folder also fails because a program is using it
- **THEN** the removal fails with the folder-in-use error saying Git already unregistered the worktree

### Requirement: Stop the Maven daemons of removed worktrees
When the repository declares the Maven provider, the cleanup dialog SHALL offer an option, checked by default, to also stop the idle Maven daemons whose last build was in one of the worktrees it removes. Stopping follows the Maven provider's rules for idle daemons, runs after the removals, and a daemon that can't be stopped SHALL NOT turn the cleanup into a failure.

#### Scenario: Option shown
- **WHEN** the repository declares the Maven provider and the user activates "Clean up"
- **THEN** the dialog shows a checked "also stop their idle Maven daemons" option

#### Scenario: Repository without the provider
- **WHEN** the repository doesn't declare the Maven provider
- **THEN** the dialog doesn't show the option and no Maven daemon is stopped

#### Scenario: Daemons stopped
- **WHEN** the option is checked and an idle Maven daemon's last build was in a removed worktree
- **THEN** that daemon is stopped and the report says how many daemons were stopped

#### Scenario: Daemon of a kept worktree
- **WHEN** an idle Maven daemon's last build was in a worktree that isn't removed, or whose removal failed
- **THEN** that daemon isn't stopped

#### Scenario: Busy daemon
- **WHEN** a Maven daemon of a removed worktree is busy when the cleanup runs
- **THEN** it isn't stopped, the worktrees are still reported as removed, and the report says the daemon was kept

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

### Requirement: Keep a branch that moved away from what the target holds
A target SHALL NOT count as holding a branch's changes (see "Recognize squash and rebase merges") when it holds an earlier state of lines the branch changed again afterwards, as after undoing part of a squash-merged change, or when that can't be ruled out. A squash-merged branch with no such lines SHALL still read as merged when the target changed its files since.

#### Scenario: Part of a squash-merged change undone
- **WHEN** a branch that changed `a.txt` and `b.txt` was squash-merged into `develop`, and a later commit of the branch puts `a.txt` back as it was
- **THEN** the branch doesn't read as merged into `develop`, its worktree isn't offered for cleanup and its branch isn't deleted as merged

#### Scenario: Some lines of a squash-merged change undone
- **WHEN** a branch that changed two lines of a file was squash-merged into `develop`, and a later commit of the branch puts one of the two lines back as it was
- **THEN** the branch doesn't read as merged into `develop`

#### Scenario: Squash merge of a branch with drafts
- **WHEN** a branch changed a line in one commit and changed it again in the next, was squash-merged into `develop`, and `develop` changed other lines of that file since
- **THEN** the branch reads as merged into `develop`

#### Scenario: Squash merge of a branch that merged its target
- **WHEN** a branch merged `develop` into itself, was then squash-merged into `develop`, and `develop` changed again a line it had already changed before that merge
- **THEN** the branch reads as merged into `develop`

#### Scenario: Lines put back that the target changed on its own
- **WHEN** a branch changed a line and put it back, was squash-merged into `develop`, a later commit of `develop` changed that line, and no merged pull request is recorded for the branch
- **THEN** it doesn't read as merged

#### Scenario: The states can't be compared
- **WHEN** Git can't list the branch's commits or run one of the merges the comparison needs, or one exceeds its timeout
- **THEN** the branch doesn't read as merged, and the rest of the worktree's status is still shown

### Requirement: Release the physical devices of removed worktrees
Removing a worktree, from the desktop app, the command line, cleanup, Claude Code's hook, Herdr or Orca, SHALL release the physical devices it holds and drop its waits for them, without running anything on the devices. A failure to release SHALL NOT fail the removal.

#### Scenario: Removed while holding
- **WHEN** `TASK-1` holds the Pixel 8 and is removed
- **THEN** the Pixel 8 is free and the next waiter for an Android device can acquire it

#### Scenario: Removed while waiting
- **WHEN** `TASK-2` waits for the A55 and is removed
- **THEN** `TASK-2` is no longer in the queue

### Requirement: Clean up from the command line only after checking the agents
When listing the machine's processes runs out of time, `taxilane clean` SHALL select and remove nothing, say on standard error that running agents couldn't be checked and exit with code 1, with or without `--yes`. When they can't be listed for any other reason, it SHALL go on and say it on standard error. Both SHALL apply in a repository and in a multirepo folder, also when Herdr, the Herdr app or Orca report agents.

#### Scenario: The scan runs out of time
- **WHEN** the user runs `taxilane clean --yes` with a merged worktree, and listing the processes runs out of time
- **THEN** nothing is removed, standard error says that running agents couldn't be checked, and the command exits with code 1

#### Scenario: The scan runs out of time while a runner reports an agent
- **WHEN** the same happens while Herdr reports an agent in another worktree
- **THEN** nothing is removed and the command exits with code 1

#### Scenario: Multirepo folder
- **WHEN** the user runs `taxilane clean --yes` in a multirepo folder with a merged group, and listing the processes runs out of time
- **THEN** no worktree is removed and the command exits with code 1

#### Scenario: Processes can't be listed while a runner reports an agent
- **WHEN** `ps` isn't available, Herdr reports an agent in one merged worktree and the user runs `taxilane clean`
- **THEN** that worktree is kept, the other merged ones are listed, and standard error says that agents outside the runners couldn't be checked

### Requirement: Check merges whatever the merge drivers
Whether a branch reads as merged SHALL NOT depend on the merge drivers that Git's attributes, `.git/info/attributes` included, name for a file. When their effect can't be ruled out, the branch SHALL read as not merged. The check SHALL NOT modify the user's attributes or Git configuration.

#### Scenario: Merge driver in the local attributes file
- **WHEN** `.git/info/attributes` sets `merge=union`, or a driver from the Git configuration that always succeeds, on a file, a branch deletes a line of it, and `develop` edited that line
- **THEN** the branch doesn't read as merged into `develop`, from any worktree of the repository

#### Scenario: Squash merge of a file with a merge driver
- **WHEN** `.git/info/attributes` sets a merge driver on a file, a branch that edits it was squash-merged into `develop`, and `develop` edited other lines of it since
- **THEN** the branch reads as merged into `develop`

#### Scenario: Merge drivers that can't be read
- **WHEN** Git fails to list the configured merge drivers
- **THEN** the branch doesn't read as merged

#### Scenario: Binary file with several fork points
- **WHEN** `.git/info/attributes` sets a merge driver on a binary file, a branch and `develop` merged each other, and each kept a different version of the file
- **THEN** the branch doesn't read as merged into `develop`

#### Scenario: Merge that takes too long
- **WHEN** the merge of the check exceeds its timeout
- **THEN** the branch doesn't read as merged, and the rest of the worktree's status is still shown

#### Scenario: Temporary files
- **WHEN** the check merges a file with a merge driver
- **THEN** its temporary files are never created in the working tree

### Requirement: Clean up in the desktop app only after checking the agents
The desktop app's cleanup SHALL check the running agents right before removing. When listing the machine's processes runs out of time, it SHALL remove nothing and show that running agents couldn't be checked. When they can't be listed for any other reason, it SHALL keep every worktree where the last listing that worked found an agent, go on with the others and show that running agents couldn't be checked. Both SHALL apply also when Herdr, the Herdr app or Orca report agents.

#### Scenario: The scan runs out of time
- **WHEN** the user confirms the cleanup of a merged worktree and listing the processes runs out of time
- **THEN** nothing is removed and the app says that running agents couldn't be checked

#### Scenario: Several projects
- **WHEN** the user confirms the cleanup of a multirepo group and the scan of one of its repositories runs out of time
- **THEN** no worktree of the group is removed

#### Scenario: The scan fails while a runner reports an agent
- **WHEN** an agent outside the runners was working in a merged worktree, and the scan before the cleanup fails while Herdr reports an agent in another one
- **THEN** both worktrees are kept and the app says that running agents couldn't be checked

#### Scenario: An earlier check already failed
- **WHEN** the scan that worked found an agent in a merged worktree, and every later check fails
- **THEN** the cleanup confirmation lists that worktree as kept, and it isn't removed

#### Scenario: The scan works again
- **WHEN** a later scan works and finds no agent in that worktree
- **THEN** the worktree can be cleaned up

#### Scenario: No agent was known
- **WHEN** the processes can't be listed on the machine and no agent was ever found in a merged worktree
- **THEN** the worktree is removed and the app says that running agents couldn't be checked

### Requirement: Report what was removed after a failure
A removal, a pruning or a branch check that fails or runs out of time during a cleanup SHALL be reported for its worktree or branch only, together with everything that was removed, and the steps that follow the removals SHALL still run for the removed worktrees. A branch that couldn't be checked or deleted SHALL be kept and reported with the reason, never as a branch that isn't merged.

#### Scenario: A branch can't be checked
- **WHEN** three merged worktrees are cleaned up with their branches and checking the second branch runs out of time
- **THEN** the three worktrees are reported as removed, the first and third branches are deleted, and the second one is reported as kept with the reason

#### Scenario: Resources of the removed worktrees after a branch failure
- **WHEN** the check of a branch runs out of time and the options to stop daemons and emulators, delete simulators and take down Compose projects are on
- **THEN** they still run for every removed worktree

#### Scenario: A removal runs out of time
- **WHEN** the first worktree is removed and removing the second one runs out of time
- **THEN** the first is reported as removed, the second as failed with the reason, and the others are still removed

#### Scenario: Pruning runs out of time
- **WHEN** a worktree is removed and pruning the records of the missing ones runs out of time
- **THEN** the first is reported as removed and each missing one as failed

### Requirement: Judge a group again on confirming
When the user confirms the cleanup of a multirepo group, the desktop app SHALL judge the whole group again with the status of its worktrees and the agents read right before removing. When one of them can no longer be cleaned up, nothing of the group SHALL be removed, and the app SHALL say so with its repository and the reason. A worktree that stops qualifying while the others are being removed SHALL be kept, and the app SHALL say so in the same way.

#### Scenario: An agent starts in a group after the confirmation opens
- **WHEN** the confirmation to clean up a group with `api` and `web` is open, an agent starts in `api` and the user confirms
- **THEN** neither worktree is removed, and the app says that nothing was removed because the agent is running in `api`'s worktree

#### Scenario: A worktree of the group changes after the confirmation opens
- **WHEN** the confirmation is open, a file of `api`'s worktree is edited and the user confirms
- **THEN** neither worktree is removed, and the app says that nothing was removed because `api`'s worktree has uncommitted changes

#### Scenario: A worktree of the group is already gone
- **WHEN** the confirmation is open, `api`'s worktree is removed from a terminal and the app reloads it, and the user confirms
- **THEN** `web`'s worktree is removed

#### Scenario: An agent starts while the group is being removed
- **WHEN** `api`'s worktree has been removed and an agent starts in `web`'s before its turn
- **THEN** `web`'s worktree is kept, and the app says that part of the group was kept because the agent is running in `web`

#### Scenario: Cleanup of several projects that isn't a group
- **WHEN** the user confirms "Clean up" for a view with several projects and an agent started meanwhile in one of the worktrees
- **THEN** only that worktree is kept and the others are removed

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

### Requirement: Delete orphaned AVD copies when cleaning up
When the repository declares the emulator provider and has orphaned AVD copies, the cleanup dialog SHALL offer an option, checked by default, to also delete them, listing them. Deleting runs after the removals, and a copy that can't be deleted SHALL NOT turn the cleanup into a failure. The cleanup of a multirepo group SHALL leave them out.

#### Scenario: Option shown
- **WHEN** the repository has two orphaned AVD copies and the user activates "Clean up"
- **THEN** the dialog shows a checked option to delete the orphaned AVD copies, with both listed

#### Scenario: No orphaned copies
- **WHEN** the repository has no orphaned AVD copies
- **THEN** the dialog doesn't show the option

#### Scenario: Cleanup without candidates but with orphans
- **WHEN** no worktree qualifies for cleanup but orphaned AVD copies exist
- **THEN** "Clean up" is enabled and the dialog offers to delete them

#### Scenario: Copies deleted
- **WHEN** the user confirms with the option checked
- **THEN** the orphaned copies are deleted and the report counts them among the deleted AVDs

#### Scenario: Option unchecked
- **WHEN** the user unchecks the option and confirms
- **THEN** the orphaned copies are kept

### Requirement: Show the AVD copies that couldn't be deleted
After a cleanup or the removal of a worktree, the desktop app SHALL show the AVD copies it couldn't delete, or couldn't look up, with the reason, until the user dismisses the notice. The worktree SHALL still be reported as removed.

#### Scenario: Cleanup leaves a copy
- **WHEN** a cleanup removes a worktree and its AVD copy can't be deleted
- **THEN** the cleanup's notice names the copy and says what to do, and the worktree counts as removed

#### Scenario: Removal leaves a copy
- **WHEN** the user removes one worktree and its emulator doesn't exit in time
- **THEN** a notice says that the emulator didn't exit and its AVD copies were kept, and the worktree disappears from the list

### Requirement: Count the emulators stopped to delete their AVD copies
The desktop app's cleanup report SHALL count every emulator it stopped, including those stopped to delete an AVD copy when the option to stop emulators is unchecked, each one once.

#### Scenario: Option unchecked
- **WHEN** the user cleans up a worktree with an AVD copy and a running emulator, with "also stop their emulators" unchecked
- **THEN** the report says that one emulator was stopped and one AVD deleted
