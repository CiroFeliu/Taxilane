## ADDED Requirements

### Requirement: The agent detector is constructed only in the engine
The architecture tests SHALL fail when production code outside `core`'s `engine` package constructs `DetectRunningAgentsUseCase`, naming the file and the line. The rule SHALL have no exception list.

#### Scenario: A command builds its own detector
- **WHEN** a file of the CLI constructs `DetectRunningAgentsUseCase`
- **THEN** the build fails naming that file and line
