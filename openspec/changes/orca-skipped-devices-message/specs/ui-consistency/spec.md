# Spec Delta

## ADDED Requirements

### Requirement: Long messages stay long enough to read
A transient message at the bottom of the desktop app SHALL stay 4 seconds, and 8 seconds when it offers an action or has more than 100 characters.

#### Scenario: Short message
- **WHEN** the app shows a message of 100 characters or fewer without an action
- **THEN** it goes away after 4 seconds

#### Scenario: Message with a reason
- **WHEN** the app says that a worktree opened in Orca without showing its devices, and why, in more than 100 characters
- **THEN** the message goes away after 8 seconds
