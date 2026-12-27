# test-double-contracts Specification

## Purpose

Keeps the fakes the tests rely on faithful to the adapters they stand for, by running the same behaviour batteries against both, so a test can't pass on behaviour the real system doesn't have.

## Requirements

### Requirement: The file system fake follows the file manager contract
A battery of file manager behaviour SHALL run against the real file manager on a temporary folder and against a coherent in-memory fake, with the same scenarios and the same expected results.

#### Scenario: Copy keeps content
- **WHEN** the battery writes a file, copies it and reads the copy, against either implementation
- **THEN** the copy has the original's content and both report it exists

#### Scenario: Path outside a root
- **WHEN** the battery asks whether `root/../other/file` or a link pointing outside `root` is inside `root`
- **THEN** both implementations answer no

#### Scenario: Listing a folder
- **WHEN** the battery lists the tree of a folder holding files, a link and a subfolder
- **THEN** both implementations return the same files and the same skipped links

#### Scenario: Writing through a link
- **WHEN** the battery writes text through a symbolic link whose target exists
- **THEN** the target has the new text and the link still points to it, in both implementations

#### Scenario: Writing through a broken link
- **WHEN** the battery writes text through a symbolic link whose target is gone
- **THEN** both implementations leave a regular file in its place and don't create the target

#### Scenario: Plain write over a link
- **WHEN** the battery writes text over a symbolic link without going through it
- **THEN** both implementations replace the link with a file and leave the target as it was

### Requirement: The in-memory fake can't hold an impossible state
The in-memory file system fake SHALL derive every answer from one tree of folders, files with content and links, so a listing, an existence check and a content read can never disagree.

#### Scenario: Deleted folder
- **WHEN** a test deletes a folder recursively in the in-memory fake
- **THEN** the folder's files no longer exist, can't be read and are not listed

#### Scenario: File inside a missing folder
- **WHEN** a test writes a file whose parent folders don't exist yet
- **THEN** the fake behaves as the real file manager does in the battery for the same case

### Requirement: The git fake follows real git
A battery of the git commands the git repositories fake models SHALL run against that fake and against real git in a temporary repository, comparing exit codes and the output the domain parses. The battery SHALL run on every operating system of the test suite.

#### Scenario: Worktree list
- **WHEN** the battery creates a repository with two worktrees, one of them locked, and lists them in porcelain format
- **THEN** the fake and real git report the same worktrees, branches and lock state

#### Scenario: Branch already checked out
- **WHEN** the battery adds a worktree for a branch another worktree has checked out
- **THEN** the fake and real git both fail, and the failure is classified the same way by the domain

#### Scenario: Command the fake doesn't model
- **WHEN** a test sends the git repositories fake a git command it doesn't model
- **THEN** the fake fails the test naming the command instead of answering success

### Requirement: The provisioning record fake follows the real store
A battery of provisioning record behaviour SHALL run against the real store on a temporary folder and against its fake, with the same scenarios and the same expected results, including the marks of provisionings in progress.

#### Scenario: Owner still running
- **WHEN** the battery starts provisioning a worktree and its process still runs
- **THEN** both stores say it is in progress and not provisioned

#### Scenario: Owner gone
- **WHEN** the battery starts provisioning a worktree and its process no longer runs
- **THEN** both stores say it isn't provisioned nor in progress

### Requirement: The file system fake knows what can't be written
The file manager battery SHALL check, against the real file manager and the in-memory fake, whether a path can be written through its link.

#### Scenario: Link to a read-only file
- **WHEN** the battery asks whether it can write through a link whose target is read-only
- **THEN** both implementations answer no, and writing through it fails and leaves the target as it was

#### Scenario: File that doesn't exist yet
- **WHEN** the battery asks whether it can write a missing file whose parent folders don't exist, under a writable folder
- **THEN** both implementations answer yes

#### Scenario: File whose folder can't be created
- **WHEN** the battery asks whether it can write a missing file under a regular file or under a link to a folder that is gone
- **THEN** both implementations answer no

### Requirement: The file system fake follows links to their end
The file manager battery SHALL check, against the real file manager and the in-memory fake, where a path ends after following its links, and whether a path with links is inside a root.

#### Scenario: Chained links and linked folders
- **WHEN** the battery asks for the real path of a chain of links and of a file under a linked folder
- **THEN** both implementations give the file at the end

#### Scenario: Links that end nowhere
- **WHEN** the battery asks for the real path of a broken link, a loop and a missing file
- **THEN** both implementations give none

#### Scenario: Broken link or loop inside a root
- **WHEN** the battery asks whether a broken link or a loop placed inside a root is inside it
- **THEN** both implementations answer no

#### Scenario: Chain that leaves the root
- **WHEN** the battery asks whether a link inside a root that ends outside it, through another link inside it, is inside the root
- **THEN** both implementations answer no

#### Scenario: Writing through a chain
- **WHEN** the battery writes text through a chain of links whose last target exists
- **THEN** the last target has the new text and every link stays, in both implementations
