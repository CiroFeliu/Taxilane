## ADDED Requirements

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
