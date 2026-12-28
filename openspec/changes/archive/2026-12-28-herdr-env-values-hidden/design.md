# Design

## Context

See proposal.md for the motivation. `CliHerdrClient` builds the argv of `pane split` and `tab create` with one `--env NAME=value` per variable of the worktree's environment, and throws `WorktreeError.HerdrCommandFailed(command, detail)` with that argv from four places: the command can't start, it times out, it exits with an error (or answers an error), and its answer lacks what was asked for.

The values travel two ways:

- `HerdrCommandFailed.command`, which the desktop app shows as technical details and `ShownErrorLog` writes to the diagnostics log.
- `HerdrCommandFailed.detail`, which is also the error's message. On a timeout it is `CommandExecutionException.TimedOut.message`, which ends with the whole command joined by spaces. The command line prints it (`taxilane: Herdr couldn't open the worktree: …`) and the desktop app logs it.

`readPane` never throws. `CliOrcaClient` and `CliHerdrAppClient` have no `--env` argument, but the openings that use them put the environment inside the agent's command line (`EnvironmentCommand`), which their own errors keep; see Non-Goals.

## Goals / Non-Goals

**Goals:**

- No `HerdrCommandFailed` built by `CliHerdrClient` holds a variable's value, in its command or in its detail, for any failure.
- The guarantee doesn't depend on the diagnostics redaction.

**Non-Goals:**

- Hiding values in the diagnostics redactor. It knows paths, the user, projects and branches, not the environment.
- `HerdrAgentNotStarted.command`, the agent's launch command the user configured: it isn't the environment Taxilane resolves and it is shown on purpose.
- The errors of the Orca and Herdr app integrations (`OrcaCommandFailed`, `OrcaAgentNotStarted`, `HerdrAppError.CommandFailed`, `HerdrAppError.AgentNotStarted`), which keep a command line that starts with the environment's assignments. It is the same kind of leak through a different shape (a shell line, quoted for POSIX or PowerShell, in four errors raised from two layers), found while reviewing this change, and it is left for a change of its own.
- The process list of the machine while Herdr's command runs: the values are arguments of a local process by Herdr's own interface.

## Decisions

### Hide the values where the error is built

A small class in `infrastructure`, in its own file (`HerdrEnvironmentValues.kt`), takes the argv that was run and gives back the argv to show, with every assignment that follows `--env` cut at its first `=` and ended with `<hidden>`, and a function that removes the values from a text. `CliHerdrClient` builds every `HerdrCommandFailed` through it, so the error never holds a value and every reader of the error (technical details, log, report, command line, any future one) is covered at once.

It works from the argv instead of from the `environment` parameter so the four throw sites, which only have the argv, need no new parameter, and a command that didn't pass an environment goes through the same code and comes out unchanged.

An argument counts as an assignment only when it follows `--env` and holds a `=`, which is how the client builds every one. Herdr's options are told apart by position alone, so an argument equal to `--env` can also be the value of another option (a worktree folder named `--env` as `--label`), and the flag after it has no `=` and stays as it is.

Alternative discarded: teaching `Redactor` the values. Every writer of the error would have to remember to redact, the command line doesn't redact at all, and the redactor would need the environment of every worktree.

Alternative discarded: dropping the `--env` arguments from the shown command. The names help to diagnose (an argument list too long, a reserved name) and aren't private.

### The explanation is cleaned too

The texts that come from outside Taxilane go through the same class before they become the detail: the system's reason when the command can't start, and Herdr's message or standard error. Every occurrence of every value is marked in the text and each marked stretch becomes one `<hidden>`, so a value that contains, overlaps or touches another is hidden whole and the placeholder is never rewritten.

A hidden stretch grows before it is replaced, so a value never leaves behind the pieces of something the diagnostics redaction would have recognised whole:

- To the whole name it is part of: the run of letters, combining marks, digits and `_ - . / \` around it. A value `-` would otherwise turn `main-repo` into `main<hidden>repo`, which the redactor no longer reads as the project's name.
- To the whole path that holds it or starts right after it, found with the redactor's own `PathFinder` (which now also gives the ranges it replaces), without known folders. A value `/` would otherwise turn `/srv/private/config` into `<hidden>srv<hidden>private<hidden>config`, and a value that ends where a path starts would leave `<hidden>/srv/private`, which isn't read as a path because nothing after a placeholder is. A path written as a `file:` address is hidden too when the value is in that word, since the redactor only reads it after the literal `file:`. The paths are looked for twice, in the text as Herdr wrote it and in the text with the values masked, because a value can also hold what ends a path: with a value `Team:`, `/srv/Team: Acme/config` reads as a path that ends at the colon until the value is masked.

A hidden value can also take away the spaces that kept a line of Herdr's answer from looking like a stack frame (`at start of open(/srv/x)` with a value ` of `), and the redactor leaves stack frames as they are. The placeholder is now a constant of `Redactor`, which never takes a line that holds it for a stack frame.

Alternative discarded: leaving values of one or two characters, or made only of separators, unhidden. A short secret would get through, and a value such as `/srv` or `repo` breaks a path or a name just the same.

Alternative discarded: teaching `PathFinder` to read `<hidden>` as part of a path. It can't rebuild a path whose separators were the value.

Besides the value as it was passed, the class looks for the forms a tool is likely to repeat it in: without its leading and trailing whitespace (the executor and the client trim standard error), and escaped as a JSON string (quotes, backslashes and control characters), and escaped as Rust's debug format prints a string, which differs from JSON in the other control characters (`\u{1b}` instead of `\u001b`). Herdr is written in Rust and whether it prints a value that way wasn't checked; the form costs nothing when it doesn't.

Taxilane's own texts hold no value and aren't cleaned, so a short value such as `1` can't distort them: `exit code 2`, `unexpected response from Herdr`, `couldn't start it`, and the timeout's message, which is built again from the time limit and the shown command instead of cleaning the one that repeats the real command.

Alternative discarded: replacing only whole `NAME=value` pairs, or only values above some length. A tool that quotes a value alone, or a short secret, would get through, and the issue asks that values never reach the error.

Alternative discarded: more escaped forms (shell quoting, URL encoding). Herdr answers JSON or plain text; forms it has no reason to produce would only make short values distort more of its answer.

### Tests are the barrier

- `core`: a test class for the new file, with the short values that break a path or a name and the option value that reads like `--env`, and cases in `CliHerdrClientTest` for the four failures of `splitPane` and `createTab` asserting the shown command and that no value is in `command`, `detail` or `message`.
- `desktopApp`: `HerdrEnvironmentInLogTest`, already written and failing, runs the real client, `ShownErrorLog`, `RotatingFileDiagnosticsLog`, the redactor and `DiagnosticReport` on eight made-up values, one shaped like a URL, with two working folders. It is extended to the four kinds of failure and to both commands, and a second test passes short values (`/`, a space, a quote, `-`, a path's start, a piece of a name) with an answer of Herdr that names folders, the project and the branch.

No architecture test is added: the rule "no value in a Herdr error" is about data, not about structure, and the tests above fail if any throw site of `CliHerdrClient` stops hiding them.

## Risks / Trade-offs

- [A short value (`1`, `true`, `/`) that also appears in Herdr's explanation or in the system's reason is replaced there together with the name or the path it is part of, which can make that text harder to read: with a value `/`, every path Herdr mentions becomes `<hidden>`] → The command and Taxilane's own texts stay intact, and the names say which variables were involved. Privacy wins over a rare loss of detail.
- [A value inside a name the redactor knows that has characters outside the run above (a branch with `@` or `+`, a project named with spaces)] → The pieces of that name around the character stay: with a project `Acme Tools` and a value `TASK`, `Acme Tools/TASK-9` becomes `Acme <hidden>`. This class doesn't know the names, and a value that is one of the name's own words leaves the rest whatever the run is; the run covers the characters project, branch and folder names usually have.
- [Herdr repeats a value in a form the class doesn't look for] → It would get through; the forms cover what Herdr's JSON and plain answers produce.
- [A future throw site in `CliHerdrClient` builds the error directly] → Every throw goes through one private function; the tests cover each existing site with an environment.
- [A value passed to Herdr in a future argument other than `--env`] → Out of reach of this class; the desktop test would still catch it for the commands it runs.
