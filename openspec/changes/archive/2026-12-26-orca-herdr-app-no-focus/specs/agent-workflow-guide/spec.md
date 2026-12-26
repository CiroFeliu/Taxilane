# Spec Delta

## RENAMED Requirements

- FROM: `### Requirement: Agents open sessions in Herdr without taking the focus`
- TO: `### Requirement: Agents open sessions without taking the focus`

## MODIFIED Requirements

### Requirement: Rules for parallel sessions
The `parallel` topic SHALL tell agents to open another session with `taxilane open <id> --<runner> --no-focus`, naming the runner in use (`--herdr`, `--orca` or `--herdr-app`), when that runner is available, or in the path `taxilane new` prints otherwise, and to talk to an open session with messages, never by typing into its terminal. The context injected at session start SHALL name the same runner.

#### Scenario: Talking to another session
- **WHEN** Herdr is the runner in use and available, and the user runs `taxilane guide parallel`
- **THEN** the output says to open the session with `taxilane open <id> --herdr --no-focus` and to talk to it with messages, not by typing into its terminal

#### Scenario: Session start with Orca in use
- **WHEN** the runner in use is Orca, Orca is installed, and a Claude Code session starts in a worktree
- **THEN** the context says to open another session with `taxilane open <id> --orca --no-focus`

### Requirement: Rule for another session in the same checkout
The `parallel` topic SHALL tell agents, when the runner in use is available, that another session in a checkout that already has one (for example the main checkout, when a worktree doesn't fit) is opened with `taxilane open <id | path> --<runner> --new --no-focus`, naming the runner in use, and that it reports the new session's name to message it. The context injected at session start SHALL NOT carry this rule.

#### Scenario: Herdr in use
- **WHEN** Herdr is the runner in use and available, and the user runs `taxilane guide parallel`
- **THEN** the output says to open another session in a checkout that already has one with `taxilane open <id | path> --herdr --new --no-focus`

#### Scenario: Runner not available
- **WHEN** no runner is available and the user runs `taxilane guide parallel`
- **THEN** the rule is listed under "Not applicable here:" with its condition

#### Scenario: Session start
- **WHEN** a Claude Code session starts in a worktree and Herdr is available
- **THEN** the context doesn't mention `--new`

### Requirement: Agents open sessions without taking the focus
Whichever the runner in use is, the `parallel` topic and the context injected at session start SHALL include `--no-focus` in the commands that open another session, and the topic SHALL say to leave it out when the person asks to be taken there. When the runner is Orca or the Herdr app, the topic SHALL also say that it has to be open already, and to ask the person to open it when it's closed.

#### Scenario: Session start with Herdr in use
- **WHEN** the runner in use is Herdr, Herdr is installed, and a Claude Code session starts in a worktree
- **THEN** the context says to open another session with `taxilane open <id> --herdr --no-focus`

#### Scenario: The person wants to go there
- **WHEN** the runner in use is available and the user runs `taxilane guide parallel`
- **THEN** the output says to leave `--no-focus` out when the person asks to be taken to the session

#### Scenario: Session start with the Herdr app in use
- **WHEN** the runner in use is the Herdr app, it's installed, and a Claude Code session starts in a worktree
- **THEN** the context says to open another session with `taxilane open <id> --herdr-app --no-focus`

#### Scenario: Guide with Orca in use
- **WHEN** Orca is the runner in use and installed, and the user runs `taxilane guide parallel`
- **THEN** the output says Orca has to be open already, and to ask the person to open it when it's closed
