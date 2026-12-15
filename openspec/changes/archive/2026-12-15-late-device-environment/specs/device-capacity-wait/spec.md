## ADDED Requirements

### Requirement: A session that waited gets its device
When a Claude Code session whose `SessionStart` hook is installed runs `taxilane emulator start --wait` or `taxilane simulator start --wait` and is served after waiting, the session's next shell commands SHALL see the acquired device's `ANDROID_SERIAL` or `IOS_SIMULATOR_UDID`, without restarting the session.

#### Scenario: Third agent waits its turn
- **WHEN** the emulator limit is 2, two worktrees hold emulators, and the agent of `TASK-3`, whose session started before, runs `taxilane emulator start --wait` and acquires console port 5558 after `TASK-1`'s lease expires
- **THEN** its next `adb` or Gradle command runs with `ANDROID_SERIAL=emulator-5558`

#### Scenario: Waited simulator
- **WHEN** the agent of `TASK-3` runs `taxilane simulator start --wait` in a session started before and is served after a wait
- **THEN** its next `xcodebuild` command sees `IOS_SIMULATOR_UDID` with the UDID of `TASK-3`'s simulator
