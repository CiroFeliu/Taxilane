# Design

## Context

`ShellCommandSplitter` lexes a command into `ShellSegment(text, words)`. `HeavyBuildCommand` reads `words` to decide whether a segment starts a heavy build and whether its Gradle arguments are only light tasks; the hook quotes `text` in its denial. Today `&` is always in `SEPARATORS`, and `>`/`<` are ordinary word characters, so `2>&1` ends a segment after the word `2>` and the redirection's tokens reach `words`.

Data behind the change: of 32 denials between 2026-12-05 and 2026-12-07, 25 were real builds, 6 were heredoc or quote false positives fixed in 1.0.1 (commit `8886809f`), and 1 (`./gradlew tasks --all -q 2>&1`) is caused by the redirection split. The installed `taxilane` is 1.2.0.

## Goals / Non-Goals

**Goals:**
- Redirections never split a segment and never reach `words`.
- The denial quotes a command that runs as written.
- The agent knows about `taxilane build run` from the session start.

**Non-Goals:**
- Long-running Maven goals (`spring-boot:run`, `quarkus:dev`) and `swift run`: not seen in the review; Maven keeps its current rule.
- No new light Gradle tasks: `compileKotlin`, `sonar` and `properties` are real work and stay heavy.
- No change to the hook's `if` matchers in the user's Claude Code settings.

## Decisions

- **Lex redirections in the splitter, not in `HeavyBuildCommand`.** The lexer recognises a redirection operator at a word boundary (optionally prefixed by digits): `&>>`, `&>`, `>>`, `>|`, `>&`, `<>`, `<&`, `>`, `<`. It appends the operator and its target word to the segment's text but not to `words`; `>&N`/`<&N`/`>&-` consume their descriptor as the target. `&` is a separator only when it doesn't start `&>` and doesn't follow `>` or `<`. Alternative discarded: stripping `2>`-like words in `HeavyBuildCommand`, which would still truncate the segment text and leave `&` splitting.
- **Heredoc and here-string operators keep their current handling.** `<<` and `<<<` are matched before the new redirection rule.
- **File descriptors only as a whole word.** As in a shell, digits are a file descriptor only when they are the whole word right before the operator (`2>err.log`); in `a2>x` the word `a2` ends at `>` and stays an argument, and `>x` is the redirection.
- **The build-turn rule goes in the session start (reversal).** The earlier decision left it out because the hook explains it when it applies. The data shows that costs one denied call per session that builds (20 sessions in three days). The line is short: "Run heavy builds and tests through the build turn: `taxilane build run -- <command>`, in the background or with a long shell timeout." It must fit the twelve-line cap of the richest context; if it doesn't, the implementation records here which other rule moves back to the guide and why.

- **Long-running Gradle tasks are left out of the hook (decided by the user).** A dev server or an app started through `taxilane build run` holds its slot until it is stopped, which is often never during a session. Leaving them out means their compile runs outside the turn, once. Discarded: compiling first in the turn and starting outside it, which needs a matching compile task for each case; and limiting the exemption to `*Browser*Run`, which would keep `run` and `hotRun` holding slots. A task counts as long-running by the last segment of its path: `run`, `hotRun`, `bootRun` or ending in `Run`; `--continuous`/`-t` count too. Mixed with any other task, the invocation stays heavy.

- **Gradle options that take a value.** The value after `-p`, `--project-dir`, `--args`, `--console`, `-x`, `--exclude-task`, `-c`, `--settings-file`, `-b`, `--build-file`, `-g`, `--gradle-user-home`, `-I`, `--init-script`, `--tests` and `--task` isn't a task, so `./gradlew -p webApp wasmJsBrowserDevelopmentRun` counts as long-running and `./gradlew help --task test` as light. Found by the code review.
- **Only an unquoted number is a file descriptor.** `"1">x` passes `1` as an argument, as in a shell.

## Risks / Trade-offs

- A redirection target that is itself a substitution (`> "$(mktemp)"`) must still yield the substitution's segments; the target is lexed with the same word rules, so `$(` inside it opens a nested lexer as today.
- A task named like `fooRun` that only builds would escape the turn. None exists in the repositories reviewed; the cost is one unturned build.
- Adding a session-start line spends context in every session in every repository, including ones that never build. One line is the accepted cost. The line also shows on the One per worktree profile, where the hook never denies: `taxilane build run` then runs the build at once, so the advice is harmless, and the session-start context doesn't know the capacity profile.
- The twelve-line cap is checked against the test's richest context (emulator, simulator, docker-compose, desktop-app and flutter providers). A worktree that also declares node, python, custom pools and has Google's `android` CLI already passed it before this change (14 lines, 15 with this one). Left for a follow-up: choosing which rules leave the session start is a product decision of its own.
- Pre-existing, not fixed here: the denial quotes the segment's raw text, so a build behind `{`, `if`, `then`, an environment assignment, or with a `>(…)`/unquoted `$(…)` redirection target is quoted in a form that `taxilane build run --` can't run as written.
