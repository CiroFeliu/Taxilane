# Spec Delta

## ADDED Requirements

### Requirement: Agents open sessions in Herdr without taking the focus
When the runner in use is Herdr, the `parallel` topic and the context injected at session start SHALL include `--no-focus` in the commands that open another session, and the topic SHALL say to leave it out when the person asks to be taken there. With another runner they SHALL NOT mention it.

#### Scenario: Session start with Herdr in use
- **WHEN** the runner in use is Herdr, Herdr is installed, and a Claude Code session starts in a worktree
- **THEN** the context says to open another session with `taxilane open <id> --herdr --no-focus`

#### Scenario: The person wants to go there
- **WHEN** Herdr is the runner in use and available, and the user runs `taxilane guide parallel`
- **THEN** the output says to leave `--no-focus` out when the person asks to be taken to the session

## MODIFIED Requirements

### Requirement: Rules for parallel sessions
The `parallel` topic SHALL tell agents to open another session with `taxilane open <id> --<runner>`, naming the runner in use (`--herdr` or `--orca`), when that runner is available, or in the path `taxilane new` prints otherwise, and to talk to an open session with messages, never by typing into its terminal. The context injected at session start SHALL name the same runner.

#### Scenario: Talking to another session
- **WHEN** Herdr is the runner in use and available, and the user runs `taxilane guide parallel`
- **THEN** the output says to open the session with `taxilane open <id> --herdr --no-focus` and to talk to it with messages, not by typing into its terminal

#### Scenario: Session start with Orca in use
- **WHEN** the runner in use is Orca, Orca is installed, and a Claude Code session starts in a worktree
- **THEN** the context says to open another session with `taxilane open <id> --orca` and doesn't mention `--no-focus`

### Requirement: Rule for another session in the same checkout
The `parallel` topic SHALL tell agents, when the runner in use is available, that another session in a checkout that already has one (for example the main checkout, when a worktree doesn't fit) is opened with `taxilane open <id | path> --<runner> --new`, naming the runner in use and adding `--no-focus` when it's Herdr, and that it reports the new session's name to message it. The context injected at session start SHALL NOT carry this rule.

#### Scenario: Herdr in use
- **WHEN** Herdr is the runner in use and available, and the user runs `taxilane guide parallel`
- **THEN** the output says to open another session in a checkout that already has one with `taxilane open <id | path> --herdr --new --no-focus`

#### Scenario: Runner not available
- **WHEN** no runner is available and the user runs `taxilane guide parallel`
- **THEN** the rule is listed under "Not applicable here:" with its condition

#### Scenario: Session start
- **WHEN** a Claude Code session starts in a worktree and Herdr is available
- **THEN** the context doesn't mention `--new`
