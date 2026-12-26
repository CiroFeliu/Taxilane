# Spec Delta

## ADDED Requirements

### Requirement: An existing release tag is accepted only on the release commit
When a release pull request is merged, the release workflow SHALL create the version's tag on the release commit, SHALL accept a tag that already points to that commit, and SHALL fail when the tag points to any other commit or can't be read. It SHALL never move or delete an existing tag.

#### Scenario: First run
- **WHEN** the release of `1.4.0` reaches the tag and `v1.4.0` doesn't exist
- **THEN** `v1.4.0` is created on the release commit

#### Scenario: Run again after the tag was created
- **WHEN** the job runs again and `v1.4.0` already points to the release commit, directly or through an annotated tag
- **THEN** the tag is left as it is and the job continues with the draft release

#### Scenario: Tag on another commit
- **WHEN** `v1.4.0` already points to a commit other than the release commit
- **THEN** the job fails with a message naming the tag and both commits, the tag stays where it was and no release is created

#### Scenario: Tag of a longer version
- **WHEN** `v1.4.0` doesn't exist and `v1.4.01` or `other/v1.4.0` does
- **THEN** `v1.4.0` is created on the release commit

#### Scenario: Tags can't be read
- **WHEN** the repository's tags can't be read
- **THEN** the job fails without creating a tag or a release

### Requirement: An existing draft release is kept
The release workflow SHALL create the version's draft release only when the version has no release, SHALL continue with a single draft that already exists without changing its title or notes, and SHALL fail when the version is already published, has several releases, or its releases can't be read.

#### Scenario: Run again before the draft was created
- **WHEN** the tag exists on the release commit, the version has no release and the job runs again
- **THEN** the draft release is created with its title and notes

#### Scenario: Run again after the draft was created
- **WHEN** the job runs again and the version already has one draft release
- **THEN** no other release is created, the draft keeps its title and notes, and the release continues with it

#### Scenario: Version already published
- **WHEN** the job runs again and the version's release is already published
- **THEN** the job fails with a message saying so, and the published release doesn't change

#### Scenario: Several drafts of the same version
- **WHEN** the version has more than one release
- **THEN** the job fails with a message naming the version and how many there are, and none of them changes

#### Scenario: Releases can't be read
- **WHEN** the repository's releases can't be read
- **THEN** the job fails without creating a release
