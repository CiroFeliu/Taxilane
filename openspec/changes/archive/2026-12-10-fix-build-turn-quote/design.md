# Design

## Context

`ShellCommandSplitter` lexes a command into `ShellSegment(text, words)`; `HeavyBuildCommand.unwrappedBuilds` returns the `text` of each segment that starts a heavy build, and `buildTurnDenial` prefixes it with `taxilane build run --`. The text is the raw segment, so whatever the shell reads before the executable (keywords, assignments) is quoted as if it were the command. Process substitutions and command substitutions end the segment, so a redirection to one is cut.

## Goals / Non-Goals

**Goals:**
- Every quoted command runs as written through `taxilane build run --`.
- Which commands are flagged doesn't change.

**Non-Goals:**
- The builtins `command` and `exec` before a build stay in the quote: the issue doesn't name them and `command` exists as a program on macOS. Left for a follow-up if a denial shows it.
- A redirection of a whole group (`{ ./gradlew test; } > log`) isn't carried over to the quoted build: it belongs to the group, not to the build's simple command.
- An unquoted `$(…)` as an ordinary argument or inside an assignment keeps its current handling (it ends the segment).

## Decisions

- **The splitter records where each word starts.** `ShellSegment` gains the offset of each word in its `text`, so the quote can be cut from the build's first word without relexing. Alternative discarded: rebuilding the quote from `words`, which loses the original quoting and redirections.
- **Word spans, not only starts.** `ShellSegment.wordSpans` gives each word's range in `text`, so an assignment is quoted without the line continuation that may follow it (`JAVA_HOME=/opt/jdk \` + newline), and the command starts right after the last word left out. A redirection before the build (`>build.log ./gradlew test`) thus stays in the quote, where the shell still applies it. Found by the code review.
- **A process substitution isn't a Gradle task.** As an argument (`./gradlew tasks >(tee tasks.log)`) it's skipped when collecting tasks, so a light invocation stays light, as it was when the splitter cut it. Found by the code review.
- **`HeavyBuildCommand.unwrappedBuilds` returns an `UnwrappedBuild(assignments, command)`.** The leading words that are keywords are dropped; assignments before the first other word go to `assignments` with their raw text; `command` is the segment's text from that word on (a launcher such as `env` or `time` stays in it). The CLI writes `assignments` before `taxilane build run --`. Keeping the `taxilane` text in the CLI keeps the domain free of the hook's wording.
- **Process substitutions are words.** `<(` and `>(` at the start of a word open a nested lexer up to the matching `)`; its raw text joins the current word and its segments join the result, so a build inside is still flagged. A `$(` or a backtick right after a redirection operator is handled the same way, as the target. Elsewhere `$(` keeps ending the segment as today.

## Risks / Trade-offs

- Pre-existing, not fixed here: an assignment after `time` (`time JAVA_HOME=/opt/jdk ./gradlew test`, valid because `time` is a bash keyword) stays inside the quote, so `/usr/bin/time` tries to run the assignment. Found by the code review; rare, and `time` is kept in the quote on purpose since it also exists as a program.

- An assignment after a keyword (`if FOO=1 ./gradlew test`) moves before `taxilane`, which is where the shell applies it.
- An assignment whose value holds a substitution (`FOO=$(cat v) ./gradlew test`) is still split by `$(` as before; the quote then starts at the build. Pre-existing and unchanged.
