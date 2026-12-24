## ADDED Requirements

### Requirement: The command line doesn't measure time with the system clock
No production source of the `cli` module SHALL read the system clock in milliseconds, so elapsed time is measured with a clock that can't be set back. The rule SHALL have no exception list.

#### Scenario: Age measured with the system clock
- **WHEN** a production file of `cli` uses `System.currentTimeMillis`, called or as a reference
- **THEN** the tests fail naming the file and the line, and asking to use a `TimeSource`

#### Scenario: Timestamps and other modules
- **WHEN** a file of `cli` reads the current date to print it, or a file of another module reads the system clock
- **THEN** the rule reports nothing for it
