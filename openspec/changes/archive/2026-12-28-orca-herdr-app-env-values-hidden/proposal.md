# Proposal

## Why

When Taxilane opens a worktree in Orca or in the Herdr app, the worktree's environment travels inside the agent's command line (`env 'NAME=value' … <agent>`, or `$env:NAME = 'value'; <agent>` in PowerShell). Four errors keep that line: a failed Orca command, a failed Herdr app command, and the two errors raised when the agent doesn't start in time. The values of the variables therefore reach the error's message, its technical details, the diagnostics log, the report meant to be pasted into an issue and the command line's output (issue #574). It is the leak the `herdr-env-values-hidden` change closed for failed Herdr commands, through a different shape.

## What Changes

- An error of the Orca or Herdr app integration shows the agent's command line with every variable as its name and `<hidden>` in place of its value: `env 'API_TOKEN=<hidden>' claude`, `$env:API_TOKEN = '<hidden>'; claude`.
- This holds for the four errors and every kind of failure: the command times out, it exits with an error, the tool answers an error or something unexpected, or the agent doesn't start in time.
- The text that explains a failed command (the timeout's message, the tool's own answer) has the values removed too, as given, as quoted for the shell and as escaped in JSON, so a tool that repeats its arguments can't bring them back.
- The values are removed where the error is built, not by the diagnostics redaction, so the desktop app's technical details, the diagnostics log, the diagnostic report and the command line's output are all covered.
- What Orca and the Herdr app are asked to run doesn't change.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `orca-integration`: new requirement, the errors of the Orca integration never show the values of the worktree's environment.
- `herdr-app-integration`: new requirement, the same for the errors of the Herdr app integration.
- `error-presentation`: the exception of "Technical details stay available" for environment values covers the Orca and Herdr app commands too.

## Impact

- `core`, domain: a new model for the agent's launch line (the text to run, the text to show and the values it carries), built by `EnvironmentCommand`; the `OrcaClient.createTerminal`, `HerdrAppClient.newSpace` and `HerdrAppClient.newTab` ports take it; `OrcaAgentLauncher`, `HerdrAppAgentLauncher` and `OpenWorktreeInOrcaUseCase` build it and raise their errors with the text to show.
- `core`, infrastructure: `CliOrcaClient` and `CliHerdrAppClient` build their errors with the shown command and a cleaned explanation; the part of `HerdrEnvironmentValues` that removes values from a text moves to a file of its own (`HiddenValues`), shared by the three clients.
- Test fixtures: `FakeOrcaClient` and `FakeHerdrAppClient` follow the ports.
- Tests: `core` unit tests for every kind of failure and both shells, a `desktopApp` test that runs the real clients and launchers, log, redactor and report on made-up values, and command line tests.
- Docs: `docs/architecture/infrastructure.md` and its Spanish translation; the roadmap bullet this change completes is removed.
