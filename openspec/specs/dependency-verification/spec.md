# dependency-verification Specification

## Purpose

Defines which downloaded dependencies are checked against checksums committed to the repository, and how those checksums are updated without hiding a change nobody expected.

## Requirements

### Requirement: Builds only use jars with a recorded checksum
The Gradle build SHALL check the SHA-256 checksum of every jar it downloads, the ones of its plugins included, against `gradle/verification-metadata.xml`, on macOS, Linux and Windows. A jar that is missing from the file or whose checksum differs SHALL fail the build. Sources and Javadoc, which only IDEs use, are exempt.

#### Scenario: Altered jar
- **WHEN** a repository serves a jar whose checksum differs from the recorded one
- **THEN** the build fails and names the artifact, the expected checksum and the actual one

#### Scenario: Dependency updated without its checksum
- **WHEN** a pull request changes a dependency's version and not the recorded checksums
- **THEN** its tests check fails and names the artifacts that are missing

#### Scenario: Same file on every system
- **WHEN** the checksums were recorded on macOS and the build runs on Linux or Windows
- **THEN** the build finds every jar it needs in the file

### Requirement: The Gradle distribution is checked
The Gradle wrapper SHALL check the SHA-256 checksum of the Gradle distribution it downloads against the one recorded in `gradle-wrapper.properties`, and SHALL fail without running it when they differ.

#### Scenario: Altered distribution
- **WHEN** the wrapper downloads a distribution whose checksum differs from the recorded one
- **THEN** it fails before running Gradle

### Requirement: One command updates the recorded checksums
The repository SHALL provide one command that, run on a single machine, records the checksums of every jar the build uses on any system, those only packaging a release needs included, and removes the entries no longer used. It SHALL fail and leave the file as it was when an artifact already recorded with the same version has a different checksum, or when a dependency can't be downloaded.

#### Scenario: Dependency updated
- **WHEN** a dependency's version changes and the command runs
- **THEN** the file lists the new version's jars and no longer lists the ones only the old version used

#### Scenario: Same version, different contents
- **WHEN** the command runs and a jar already recorded now has another checksum for the same version
- **THEN** it fails, names the artifact, and the file doesn't change

#### Scenario: Repository out of reach
- **WHEN** the command runs and a repository doesn't answer for one dependency
- **THEN** it fails and the file doesn't change

### Requirement: Docs tools are installed from recorded hashes
CI SHALL install the documentation tools from `requirements-docs.txt`, which lists every package of the tree with its version and hashes, accepting only prebuilt packages, and SHALL fail when a package is missing from the file or doesn't match. It SHALL install the OpenSpec CLI without running install scripts.

#### Scenario: Altered package
- **WHEN** the package index serves a file whose hash isn't in `requirements-docs.txt`
- **THEN** the documentation check fails before building the site

#### Scenario: Transitive package not listed
- **WHEN** a documentation dependency needs a package that `requirements-docs.txt` doesn't list
- **THEN** the documentation check fails and names the package
