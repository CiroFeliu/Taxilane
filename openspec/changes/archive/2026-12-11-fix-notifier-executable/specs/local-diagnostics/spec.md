## ADDED Requirements

### Requirement: Failed notifications are recorded
The desktop app and the command line SHALL record in the diagnostics log every macOS notification the helper couldn't post: when the helper can't be started, with the reason, and when it exits with a code other than 0, with the code and its meaning (2 wrong arguments, 3 notification permission denied, 4 posting failed). The command line SHALL apply the same placeholders as the desktop app to the user's name, home folder and absolute paths before writing.

#### Scenario: Permission denied from the command line
- **WHEN** a Claude hook runs `taxilane` while the app is closed and the helper exits with 3
- **THEN** `~/.taxilane/logs/diagnostics.log` gets an entry of the failed notification kind that says the helper exited with 3, notification permission denied

#### Scenario: Unknown exit code
- **WHEN** the helper exits with 126
- **THEN** the entry gives the code 126 and the helper's error output

### Requirement: A repeated notification failure is recorded once
A failed notification with the same message as the diagnostics log's last entry SHALL NOT be recorded again, so a user who doesn't allow notifications doesn't push other entries out of the diagnostic report.

#### Scenario: Repeated failure
- **WHEN** notifications aren't allowed and three notifications in a row fail with exit code 3
- **THEN** the log gets one entry for them
