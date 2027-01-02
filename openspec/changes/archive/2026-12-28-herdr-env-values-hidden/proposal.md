# Proposal

## Why

When a Herdr command that opens a pane or a tab fails, the error keeps the whole command, including its `--env NAME=value` arguments, and a timeout repeats that command in the error's message. The values of a worktree's environment variables therefore reach the error's technical details, the diagnostics log, the report meant to be pasted into an issue and the command line's output (issue #559). Today most values are hidden only by accident, because the path redaction swallows the words after the working folder; a value shaped like a URL reaches the report whole.

## What Changes

- An error about a failed Herdr command shows every `--env` argument as `NAME=<hidden>`: the variable's name stays, its value is never kept.
- This holds for every kind of failure: the command can't start, it times out, it exits with an error, or Herdr answers something unexpected.
- The text that explains the failure (the timeout's message, the system's reason, Herdr's own answer) has the values removed too, so a tool that repeats its arguments can't bring them back.
- The values are removed where the error is built, not by the diagnostics redaction, so the desktop app's technical details, the diagnostics log, the diagnostic report and the command line's output are all covered.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `herdr-integration`: new requirement, a failed Herdr command never shows the values of the environment it passed.
- `error-presentation`: "Technical details stay available" no longer promises the command unchanged when it carries environment values.

## Impact

- `core`: `CliHerdrClient` (how it builds `HerdrCommandFailed`) and a new file next to it that hides the values.
- Tests: `core` unit tests for every kind of failure, and a `desktopApp` test that runs the real client, log, redactor and report on made-up values.
- No change to what Herdr is asked to run or to the configuration.
- The Orca and Herdr app integrations are left as they are: their errors keep the agent's command line, which starts with the environment's assignments, and hiding those is a change of its own (see design.md).
