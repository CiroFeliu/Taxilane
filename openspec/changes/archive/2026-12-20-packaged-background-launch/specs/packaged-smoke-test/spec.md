# Spec Delta

## ADDED Requirements

### Requirement: Background commands of the installed app are smoke tested
On every operating system, the smoke test SHALL run `taxilane hook session-start` with the installed command as inside a Herdr pane, and fail unless it exits with code 0, prints the workflow rules and leaves no background failure in the diagnostics log. On macOS and Linux it SHALL also check that the background command reported to Herdr, with a stand-in `herdr` on the `PATH`.

#### Scenario: Background command reaches Herdr
- **WHEN** the hook runs on macOS or Linux with a stand-in `herdr` that records its calls
- **THEN** the hook succeeds and, within 30 seconds, the stand-in has recorded the clear of that pane

#### Scenario: Runtime without what the background command needs
- **WHEN** the packaged app can't start its background command
- **THEN** that operating system's job fails, showing the hook's output and the diagnostics log

#### Scenario: Windows
- **WHEN** the hook runs on Windows through the installed `taxilane.cmd`
- **THEN** it exits with code 0, prints the workflow rules and the diagnostics log has no background failure
