# Spec Delta

## ADDED Requirements

### Requirement: Files tests read are inputs of their task
Every file of the repository that a test source names and opens through a relative path SHALL be an input of the Gradle task that runs that source, so editing the file runs the test again instead of reusing a previous result. The tests SHALL fail naming the source, its line, the file and the build script that lacks it.

#### Scenario: Undeclared file
- **WHEN** a test of `desktopApp` reads `icons/icon.png` from its module's folder and the module's `test` task doesn't declare `desktopApp/icons/icon.png`
- **THEN** the tests fail naming that test, its line, the file and `desktopApp/build.gradle.kts`

#### Scenario: Path in pieces
- **WHEN** a test of `cli` opens `Path.of("..", "integrations", "herdr", "herdr-plugin.toml")` and the module's `test` task doesn't declare that file
- **THEN** the tests fail naming `integrations/herdr/herdr-plugin.toml`

#### Scenario: File named elsewhere in the build script
- **WHEN** a module's build script names the file only outside the task that runs the test, such as in the packaging settings or in another test task
- **THEN** the tests fail naming that file

#### Scenario: Files declared by pattern
- **WHEN** a test reads a Kotlin source that its task declares through a pattern such as `cli/src/**/*.kt`
- **THEN** no violation is reported for it

#### Scenario: Pattern that Gradle doesn't expand
- **WHEN** a task declares its files with a wildcard in a place where Gradle takes it as a literal name, such as `files("desktopApp/icons/*.png")`
- **THEN** the tests fail naming each file read through it

#### Scenario: Shared fixture
- **WHEN** a shared test fixture names and opens a file of the repository
- **THEN** the tests fail asking to open it in the test that needs it

#### Scenario: Sample path
- **WHEN** a test that stays in its module uses `"gradle.properties"` as the name of a temporary file and the repository's root has a file with that name
- **THEN** no violation is reported for it

#### Scenario: Only the Herdr plugin manifest changes
- **WHEN** only `integrations/herdr/herdr-plugin.toml` changes since the last successful test run
- **THEN** `./gradlew :cli:test` runs the tests again instead of reporting them up to date
