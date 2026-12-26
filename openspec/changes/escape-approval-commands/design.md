## Context

`ShellQuoting.posixCommand` turns an argv list into a line to read. It quotes the words that need it and keeps their characters. The CLI builds the review in `subjectLines` (`TaxilaneCli.kt`) and `poolDeclarationLines` (`CustomPoolText.kt`); the app, in `ApprovalSubjectLines`, which its three approval screens share. None of them escapes anything. The names and paths of multirepos are already escaped with `printable`.

Variables, their templates, `envFile` and the pools' variables are rejected on reading when they have an invisible character. Commands are not.

## Goals / Non-Goals

**Goals:**
- What is shown for approval can't look like something else.
- A new text can't show a declared command unescaped without a test failing.

**Non-Goals:**
- Rejecting commands with these characters.
- The JSON output, which programs read and need exact.
- Errors of a command that was already approved and failed (`PostCreateCommandFailed`, a pool's `CommandFailed`, the app's technical details). They aren't shown to decide an approval.
- Visible look-alikes, such as a Cyrillic `а`.

## Decisions

**Commands are escaped, not rejected.** A line break can be deliberate, for example in `sh -c` or `python -c`. Escaped, the person sees it and decides. Discarded: rejecting them as in `env`, which breaks valid declarations; and rejecting all but line breaks, which adds a second rule about what a command can hold when showing it already solves the problem.

**`posixCommand` becomes `shownCommand` and escapes.** All its callers build text and none runs the result, so no helper is left that turns an argv list into an unescaped line. It escapes after quoting. Discarded: wrapping each call in `printable`, which the next text could forget.

**The variables and the environment file are escaped too.** Reading rejects these characters today, but the review doesn't depend on it.

**The CLI's review moves to `ApprovalText.kt`.** `TaxilaneCli.kt` is near its length cap, which goes down to its new length.

**Barrier.** An architecture rule fails when a text of the CLI or the app joins a declared command by itself or interpolates one without `shownCommand`. It reads the source's text and doesn't follow a command under another name; a test per surface with an invisible character in every field covers that.

## Risks / Trade-offs

- [A command shown with escapes can't be pasted to run it] → `trust --json` gives the exact one.
- [A command with the literal text `\u202e` looks the same as an escaped character] → The approval covers the exact value, so approving one doesn't approve the other. A test checks it.
