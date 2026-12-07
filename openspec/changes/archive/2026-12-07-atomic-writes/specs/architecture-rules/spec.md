## ADDED Requirements

### Requirement: Atomic moves happen only in the shared helper
No production source SHALL move files with the atomic move option except the shared atomic write helper, so every atomic write cleans up after a failure the same way. The rule SHALL have no exception list.

#### Scenario: Hand-written atomic write
- **WHEN** an infrastructure file creates a temporary file and moves it into place with the atomic move option itself
- **THEN** the tests fail naming the file and the line, and asking to use the shared helper

#### Scenario: The helper itself
- **WHEN** the shared helper's file uses the atomic move option
- **THEN** the rule reports nothing for it

#### Scenario: Option named in a string or a test
- **WHEN** the option's name appears only in a string literal, or in a test source
- **THEN** the rule reports nothing for it
