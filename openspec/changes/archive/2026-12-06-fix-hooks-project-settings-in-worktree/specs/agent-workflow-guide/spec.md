## MODIFIED Requirements

### Requirement: Install the guide for agents without hooks
`taxilane guide install` SHALL write into an instructions file a block delimited by markers that says to run `taxilane guide` for Taxilane's workflow rules and nothing else of the catalog. The file is chosen with `--agent <codex|cursor|gemini>` for that agent's user-level file, `--project` for the current worktree's `AGENTS.md`, or `--file <path>`. It SHALL create the file when missing, keep every line outside the markers, show what it will write and ask first unless `--yes` is given.

#### Scenario: Gemini's user file
- **WHEN** the user runs `taxilane guide install --agent gemini --yes`
- **THEN** Gemini's user-level instructions file contains the block once, and its other content is unchanged

#### Scenario: Project scope
- **WHEN** the user runs `taxilane guide install --project --yes` inside a repository
- **THEN** the repository's `AGENTS.md` gets the block and the user-level files are untouched

#### Scenario: Project scope from a linked worktree
- **WHEN** the user runs `taxilane guide install --project --yes` inside a linked worktree
- **THEN** the worktree's `AGENTS.md` gets the block, the main checkout's is untouched, and `taxilane guide status` there reports the worktree's file as `project`

#### Scenario: Declined
- **WHEN** the user answers no to the confirmation
- **THEN** nothing is written and the command exits with code 0

#### Scenario: No target
- **WHEN** the user runs `taxilane guide install` with none of `--agent`, `--project` or `--file`
- **THEN** a usage error listing the options is printed and nothing is written

### Requirement: Don't inject the same rules twice
`taxilane guide status` SHALL warn when Claude Code's `SessionStart` hook is installed, in the user settings or in the current working tree's `.claude/settings.json`, and a target file read by Claude Code, or one given with `--file`, also has the block, since both would give the rules to the same session.

#### Scenario: Both present
- **WHEN** the hook is installed and the repository's `AGENTS.md`, which Claude Code reads through `CLAUDE.md`, has the block
- **THEN** the status warns that Claude Code gets the rules twice

#### Scenario: Hook in a linked worktree's settings
- **WHEN** the hook is installed only in a linked worktree's `.claude/settings.json`, that worktree's `AGENTS.md` has the block, and the user runs `taxilane guide status` inside it
- **THEN** the status warns that Claude Code gets the rules twice
