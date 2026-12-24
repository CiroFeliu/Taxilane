## MODIFIED Requirements

### Requirement: A project that can't be read doesn't stop the others
When a registered project's repository folder no longer exists or isn't a Git repository, also when it is inside another one, `taxilane status --all` SHALL still read every other project and exit with code 0. In text it SHALL print the project's line followed by `error: <reason>`; in JSON its element SHALL have `repository` set to the registered path, `mainBranch: null`, an empty `worktrees` array and `error` with the reason.

#### Scenario: A registered repository was deleted
- **WHEN** `~/projects/deleted-repo` and `~/projects/main-repo` are registered, the first folder no longer exists, and the user runs `taxilane status --all --json`
- **THEN** the element for `deleted-repo` has `error` naming the missing folder, `mainBranch: null` and `worktrees: []`, the element for `main-repo` has its worktrees and `error: null`, and the command exits with code 0

#### Scenario: A registered folder inside another repository lost its own
- **WHEN** `~/projects/product` is a Git repository, `~/projects/product/app` is a registered project whose `.git` was deleted, and the user runs `taxilane status --all --json`
- **THEN** the element for `app` has `error` saying that no Git repository was found at `~/projects/product/app`, and `worktrees: []`, instead of the worktrees of `~/projects/product`

## ADDED Requirements

### Requirement: Watch a multirepo folder
In a multirepo folder, also when it is given as the path, `taxilane status --watch --json` SHALL print one line for the whole multirepo: the document `status --json` prints there, for the repositories declared when the watch started. It SHALL read every repository again when the watched Git metadata of any of them changed. A repository that can't be read SHALL show under `failures` without ending the watch.

#### Scenario: Watching a multirepo folder
- **WHEN** the user runs `taxilane status --watch --json` in an approved multirepo folder, whether or not the folder is a Git repository, or from another directory with that folder as the path
- **THEN** each line is the document `taxilane status --json` prints there, with its `groups`, `ungrouped` and `failures`

#### Scenario: A change in one repository of a multirepo
- **WHEN** the watch runs in a multirepo folder and a commit is made in a worktree of one of its repositories
- **THEN** by the next check it prints one new line with every group

### Requirement: A multirepo's other repositories don't stop the status of one
Inside a repository of an approved multirepo, `taxilane status`, with or without `--watch`, SHALL print that repository's status even if another repository of the multirepo is missing or the declaration has an error. In the multirepo folder it SHALL still fail naming the problem.

#### Scenario: Another repository is missing
- **WHEN** the folder of `api` doesn't exist and the user runs `taxilane status --json`, or `taxilane status --watch --json`, inside `app`, another repository of the same multirepo
- **THEN** it prints the status of `app`

### Requirement: The watch doesn't reuse a failed Git read
When Git fails while the watch reads a repository or a multirepo, in whole or only for one worktree, the main branch or the recorded bases, the next check SHALL read it again even if its Git metadata didn't change.

#### Scenario: The listing fails once
- **WHEN** a check can't list the worktrees of `main-repo` because Git ran out of time, and Git answers on the next check
- **THEN** the next check prints the line with the state read again, without waiting for a minute to pass

#### Scenario: One worktree's status fails once
- **WHEN** a check can't read the status of one worktree, and Git answers on the next check
- **THEN** the next check prints the line with that worktree's status

### Requirement: The watch doesn't depend on the system clock
The watch SHALL measure the time since its last read with a clock that changes to the system clock don't affect.

#### Scenario: System clock set back
- **WHEN** the watch is running, the system clock is set back an hour and a file is edited without staging it
- **THEN** a line with its new `uncommittedChanges` is printed within a minute and the interval
