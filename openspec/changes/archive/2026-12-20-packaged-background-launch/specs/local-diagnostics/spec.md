# Spec Delta

## ADDED Requirements

### Requirement: Background commands that can't start are recorded
When the command line can't start a background command, it SHALL add an entry to the diagnostics log naming the command and the reason, under the same redaction as any other entry and without the command's own arguments.

#### Scenario: Executable missing
- **WHEN** a hook can't start `taxilane hook herdr-state` because the executable doesn't exist
- **THEN** the diagnostics log gains an entry naming `taxilane hook herdr-state` and the system's error, without the session or the pane
