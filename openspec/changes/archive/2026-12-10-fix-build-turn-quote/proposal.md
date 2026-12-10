# Proposal

Issue: #388 (https://github.com/CiroFeliu/Taxilane/issues/388)

## Why

`taxilane hook build-turn` answers a heavy build run outside the build turn with the raw text of the flagged segment prefixed with `taxilane build run --`. `taxilane build run` runs its arguments as argv, without a shell, so some quoted commands don't run as written:

- A shell keyword or grouping before the build: `{ ./gradlew test; } > log` is answered with `taxilane build run -- { ./gradlew test`, and `if ./gradlew test; then …` with `taxilane build run -- if ./gradlew test`.
- An environment assignment: `JAVA_HOME=/opt/jdk ./gradlew test` is answered with `taxilane build run -- JAVA_HOME=/opt/jdk ./gradlew test`, which tries to run `JAVA_HOME=/opt/jdk` as the command.
- A redirection target that is a process or command substitution: `./gradlew test 2> >(tee err.log)` and `./gradlew test > $(mktemp)` are cut after the operator (`taxilane build run -- ./gradlew test 2> >`).

Found by the code review of #387.

## What Changes

- The denial leaves out the shell keywords and grouping (`{`, `!`, `if`, `elif`, `then`, `else`, `do`, `while`, `until`) that come before the build.
- Environment assignments before the build go before `taxilane`: `JAVA_HOME=/opt/jdk taxilane build run -- ./gradlew test`.
- A process substitution (`<(…)`, `>(…)`) is read as one word, and a command substitution (`$(…)` or backticks) used as a redirection target stays part of the redirection, so the quoted build keeps it whole. The commands inside both are still checked for builds.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `build-turn`: new requirement: the denial quotes a command that runs as written (keywords left out, assignments before `taxilane`, substitutions as redirection targets kept whole).

## Impact

- `core/src/main/kotlin/dev/taxilane/domain/model/ShellCommandSplitter.kt`, `HeavyBuildCommand.kt` and their tests.
- `cli/src/main/kotlin/dev/taxilane/cli/BuildTurnText.kt`, `BuildTurnCommands.kt` and `BuildCommandsTest`.
- `docs/guide/cli.md` and `cli.es.md`, the `hook build-turn` row.
- No change to `taxilane build run`, the slots, which commands are flagged, or the session-start rules.
