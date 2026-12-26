# Spec Delta

## ADDED Requirements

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
