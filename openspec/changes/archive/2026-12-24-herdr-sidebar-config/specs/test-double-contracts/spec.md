## MODIFIED Requirements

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
