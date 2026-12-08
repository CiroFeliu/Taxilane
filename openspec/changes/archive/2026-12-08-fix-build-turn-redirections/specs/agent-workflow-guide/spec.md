## MODIFIED Requirements

### Requirement: Rules for the build turn
The `resources` topic SHALL tell agents, in every repository and on every platform, to run heavy builds and tests (Gradle, Maven, `xcodebuild`, `swift build` and `swift test`) through `taxilane build run -- <command>`, in the background or with a long enough shell timeout since it can wait up to 30 minutes for a slot. The session-start context SHALL carry the rule as one short line, so the agent runs its first build through the build turn instead of learning about it from the hook's denial.

#### Scenario: Guide
- **WHEN** the user runs `taxilane guide resources` in any repository
- **THEN** the output says to run heavy builds through `taxilane build run --`

#### Scenario: Session context
- **WHEN** a Claude Code session starts in a worktree of a Gradle repository
- **THEN** the context has one line that says to run heavy builds and tests through `taxilane build run -- <command>`
- **THEN** the session-start context of a worktree that declares the emulator, simulator, docker-compose, desktop-app and flutter providers still fits twelve lines
