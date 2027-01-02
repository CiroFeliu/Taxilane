# Design

## Context

See proposal.md for the motivation. Checked in the code before designing:

- `OpenWorktreeInOrcaUseCase` and `HerdrAppAgentLauncher.start` build the agent's line with `EnvironmentCommand.posix` or `EnvironmentCommand.powershell`: `env 'NAME=value' … <agent>` or `$env:NAME = 'value'; …; <agent>`.
- `CliOrcaClient.createTerminal` passes the line in `--command`. `WorktreeError.OrcaCommandFailed(command, detail)` keeps the argv when the command times out, exits with an error, answers an error or answers without the terminal. On a timeout the detail is `CommandExecutionException.TimedOut.message`, which ends with the whole command, and the detail is part of the error's message.
- `CliHerdrAppClient.newSpace` and `newTab` pass `["/bin/sh","-c",line]` (or the PowerShell argv) as a JSON array in `--argv`, kept by `HerdrAppError.CommandFailed` in the same four failures.
- `OrcaAgentLauncher.start` and `HerdrAppAgentLauncher.start` raise `OrcaAgentNotStarted(handle, line)` and `HerdrAppError.AgentNotStarted(terminal, line)`, whose message quotes the line.
- A command that can't start becomes `OrcaNotInstalled` or `HerdrAppError.NotInstalled`, objects without the command, in both clients: nothing leaks there.
- Readers of those errors: `Strings.describe` (technical details), `ShownErrorLog`, `RotatingFileDiagnosticsLog`, `DiagnosticReport`, and the command line, which prints `error.message`. The openings' `--json` output (`OrcaOpening`, `RunnerOpening`) never holds the line.
- `HerdrAgentNotStarted.command` holds only the agent's command, without the environment (Herdr gets it through `--env`).
- Group and multirepo openings start the agent without variables.

## Goals / Non-Goals

**Goals:**

- None of the four errors holds a variable's value, in its command, its detail or its message, for any failure and either shell.
- The guarantee doesn't depend on the diagnostics redaction.
- A new caller of the ports can't pass a line with values without saying which they are.

**Non-Goals:**

- The agent's own command (the one the user configured, with the session name): it is shown on purpose.
- The process list of the machine while the tool runs, and what Orca or the Herdr app do with the line once they have it.
- `TerminalLaunchFailed`, raised by "Open in terminal": its detail is what the terminal's tool wrote on standard error, which on Windows can repeat a line with PowerShell assignments. It isn't in issue #574 and is left as a roadmap follow-up.

## Decisions

### The builder of the line says what to show

A new domain model, `AgentLaunchLine` (its own file in `domain/model`), holds the text to run, the text to show and the values the text carries. `EnvironmentCommand.launchLine(variables, command, powershell)` is its only builder with values: the shown text is the same line built with `<hidden>` in place of every value, so the quoting of each shell is reused instead of parsed back. Its `toString` gives the shown text, so interpolating or logging the object by mistake doesn't leak.

The values it lists are each value as given and as it is written in the line (with the shell's escaping of quotes), which is what a tool that repeats the line would print.

Alternative discarded: recovering the values by parsing the line in the clients, as `HerdrEnvironmentValues` does with `--env`. A shell line has no delimiter a value can't contain; whoever builds it is the only one who knows where the values are.

Alternative discarded: passing the variables to the ports and letting each client build the line. The Orca and Herdr app clients would each need the shell rules, and the launchers, which raise two of the four errors, need the shown text too.

### The ports take the launch line

`OrcaClient.createTerminal` takes an `AgentLaunchLine` instead of a string, and `HerdrAppClient.newSpace` and `newTab` take the shell's argv prefix and the `AgentLaunchLine` instead of the full argv. The type is the barrier at the port: a line can't reach a client without its shown form. `AgentLaunchLine.plain(text)` is for a command without environment.

The launchers raise `OrcaAgentNotStarted` and `HerdrAppError.AgentNotStarted` with the shown text. `OrcaAgentLauncher.start` keeps its `line` parameter, now returning an `AgentLaunchLine`, so `ENGINE_DEFAULT_EXCEPTIONS` doesn't change.

### The clients show the hidden command and clean the explanation

Each client builds the argv twice, with the text to run and with the text to show, runs the first and raises every error with the second. The timeout's message is built again from the time limit and the shown command. The texts that come from the tool (its error message, or standard error) go through a value remover; Taxilane's own texts (`exit code N`, `unexpected response from …`) don't, so a short value can't distort them.

The remover (`HiddenValues.kt`) is the algorithm of `HerdrEnvironmentValues.hide`, moved to a file of its own so the three clients share it: every occurrence of every form of every value is marked, a path or a name that holds a marked stretch is marked whole, and each marked stretch becomes one `<hidden>`. `HerdrEnvironmentValues` keeps its argv parsing and gives its extra form (Rust's debug escapes). For a launch line the forms are each listed value, also trimmed, each also escaped as a JSON string once and twice, with and without the optional `\/` escape of slashes: the Herdr app gets the line inside a JSON array, so its answer can repeat it escaped, and escaped again inside a JSON answer Taxilane couldn't read and shows raw.

Every value is looked for in the explanation, whatever its length, and the path or the name around it is hidden whole, as failed Herdr commands do. The maintainer first chose to leave values shorter than four characters (`/`, `80`), since replacing them broke the paths of the tool's answer and the diagnostics redaction no longer recognized them; the Herdr fix, merged meanwhile, solved that by hiding the whole path, and the maintainer chose the same rule for the three integrations. An explanation can lose more than the value (a short value hides every path and number that contains it), which is the safe side.

`<hidden>` is the domain's `Redactor.HIDDEN_PLACEHOLDER`, used by the line's builder and by the remover.

Alternative discarded: cleaning the whole error (command included) with the remover instead of building the shown argv. Replacing text inside a quoted shell line or a JSON array can leave the names unreadable, and a short value would distort the rest of the command.

### Tests are the barrier

- `core`: unit tests of `AgentLaunchLine` and `EnvironmentCommand.launchLine` (both shells, quotes, empty value, no variables), of the remover, of each client for every failure (command, detail and message without values) and of each launcher's not-started error.
- `desktopApp`: one test that runs the real clients and the real launchers, `ShownErrorLog`, `RotatingFileDiagnosticsLog`, the redactor and `DiagnosticReport` on eight made-up values, one shaped like a URL, for both integrations, both shells, every kind of failure and two working folders, written first and seen failing.
- `cli`: `open --orca` and `open --herdr-app` that time out print the names and no value.

No architecture test is added: "no value in these errors" is about data. The structural part is held by the ports' types, which the compiler checks, and the tests above fail if a throw site stops using the shown command.

## Risks / Trade-offs

- [A short or common value (`/`, `80`, `true`) hides every path, name and number of the tool's explanation that contains it, so the explanation can say little] → Accepted: the command, with the variables' names, and the exit of the tool are still there, and a value never gets through.
- [The tool repeats a value in a form the remover doesn't look for (URL-encoded, `\u` escapes, another shell's quoting)] → It would get through in the explanation only; the command never holds it. The forms cover the line as passed and JSON.
- [A future throw site builds the error with the argv that was run] → Each client builds its errors through one private function that only knows the shown argv; the tests cover each failure with an environment.
- [A future caller builds a line with values through `AgentLaunchLine.plain`] → `EnvironmentCommand.launchLine` is the documented builder and the only one the openings use; the desktop test runs the real openings' launchers.
