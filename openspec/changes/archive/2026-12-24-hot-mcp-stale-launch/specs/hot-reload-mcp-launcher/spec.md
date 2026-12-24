## MODIFIED Requirements

### Requirement: Refresh a stale launch
The command SHALL read the launch again when any of the repository's Gradle build files, its version catalogs, its Gradle wrapper properties or its build logic files (those of `buildSrc` and the included builds, leaving out their build outputs) was changed, added or deleted after the launch was kept, or when the kept Java executable or a file of the kept classpath no longer exists.

#### Scenario: Plugin version bumped
- **WHEN** the version catalog changed after the launch was kept
- **THEN** the launch is read again before it is printed

#### Scenario: Plugin version bumped in a convention plugin
- **WHEN** a source file of `buildSrc` or of an included build was changed, added or deleted after the launch was kept
- **THEN** the launch is read again before it is printed

#### Scenario: Build logic compiled
- **WHEN** only the build outputs of `buildSrc` or of an included build changed after the launch was kept
- **THEN** the kept launch is printed without invoking Gradle

#### Scenario: Gradle cache cleaned
- **WHEN** a jar named in the kept classpath was deleted
- **THEN** the launch is read again before it is printed

## ADDED Requirements

### Requirement: Refresh a launch of another origin
The kept launch SHALL record the version of Taxilane and the way it read the launch from Gradle, and the command SHALL read the launch again when either differs. A kept launch without that record SHALL count as stale, not as an error.

#### Scenario: Taxilane updated
- **WHEN** the launch was kept by another version of Taxilane
- **THEN** the launch is read again before it is printed

#### Scenario: Launch kept without a record
- **WHEN** the kept launch was written by a version that recorded no origin, or was left by an interrupted run
- **THEN** the launch is read again and the command exits with status 0

### Requirement: Argument file follows the kept launch
The printed argument file SHALL always correspond to the kept launch. When it is missing or differs from it, the command SHALL write it again from the kept launch, without invoking Gradle.

#### Scenario: Argument file older than the launch
- **WHEN** the argument file holds an earlier launch than the kept one
- **THEN** the command writes it again from the kept launch before printing its path

#### Scenario: Argument file deleted
- **WHEN** the argument file was deleted and the kept launch is current
- **THEN** the command writes it again without invoking Gradle
