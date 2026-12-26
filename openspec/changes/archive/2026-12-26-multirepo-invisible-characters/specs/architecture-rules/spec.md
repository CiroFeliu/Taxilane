## ADDED Requirements

### Requirement: One place decides what an invisible character is
Only one production source SHALL decide which characters are invisible; no other SHALL classify characters by their Unicode category to do it.

#### Scenario: Second definition
- **WHEN** another production file declares a pattern with the Unicode format category
- **THEN** the tests fail naming that file and line

### Requirement: Texts escape a multirepo's name and paths
In the CLI and the desktop app, no text SHALL include the name, the folder, the declaration path or the worktrees root of a multirepo without escaping its invisible characters.

#### Scenario: Name in a message
- **WHEN** a command prints a text that includes the multirepo's name as it is
- **THEN** the tests fail naming that file and line

#### Scenario: Escaped name
- **WHEN** the same text includes the name escaped
- **THEN** the tests pass

## MODIFIED Requirements

### Requirement: Sources have no invisible characters
No Kotlin source of any source set and no Gradle script SHALL contain a literal invisible character, as Taxilane defines it for the values it escapes and rejects, except the tabs and line breaks of the source itself. A test that needs one SHALL write it as an escape, so a diff shows what the code says.

#### Scenario: Bidirectional override in a test
- **WHEN** a test file contains `"product` followed by a literal U+202E and `ipa"`
- **THEN** the tests fail naming that file, line and code point

#### Scenario: Character outside the basic plane
- **WHEN** a production file contains a literal tag character such as U+E0049
- **THEN** the tests fail naming that file, line and code point

#### Scenario: Byte order mark in a Gradle script
- **WHEN** a Gradle script starts with a literal U+FEFF
- **THEN** the tests fail naming that script and line 1

#### Scenario: Blank letter
- **WHEN** a production file contains a literal U+3164
- **THEN** the tests fail naming that file, line and code point

#### Scenario: Escaped character
- **WHEN** a file contains `"product\u202Eipa"` or a non-ASCII letter such as `ñ`
- **THEN** no invisible character is reported for it
