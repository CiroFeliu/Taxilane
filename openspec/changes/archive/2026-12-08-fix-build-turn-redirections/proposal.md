# Proposal

Issue: #386 (https://github.com/CiroFeliu/Taxilane/issues/386)

## Why

A review of the build-turn hook's denials from 2026-12-05 to 2026-12-07 found 32 denied commands. 25 were real builds, 6 were false positives that 1.0.1 already fixed (tool names inside heredocs and quotes), and 1 is still a false positive in 1.2.0: `./gradlew tasks --all -q 2>&1 | grep sonar`.

The cause is that the hook's shell splitter treats every `&` as a command separator, also the `&` of a redirection (`2>&1`, `>&2`, `&>`). The tokens of a redirection (`>`, `2>`, the target file) are then read as arguments, so Gradle counts them as tasks and a light invocation such as `./gradlew tasks > tasks.txt` is denied. The same split truncates the suggested command: `./mvnw -q test 2>&1 | tail -30` is answered with `taxilane build run -- ./mvnw -q test 2>`, which doesn't run as written.

The 25 real builds came from 20 sessions, and in each the agent learned about `taxilane build run` only when the hook denied its first build. A short line in the session-start context saves that wasted call.

## What Changes

- The hook's shell splitter reads redirections (`>`, `>>`, `<`, `>|`, `<>`, `N>`, `N>&M`, `>&N`, `&>`, `&>>`) as part of the simple command, not as separators. Their operators and targets stay in the segment's text and are left out of the words that build detection reads.
- Light invocations with a redirection (`./gradlew tasks > tasks.txt`, `./gradlew --stop 2>&1`) are allowed.
- The denial quotes the whole build segment with its redirections, e.g. `taxilane build run -- ./mvnw -q test 2>&1`.
- Gradle invocations that keep running after compiling (dev servers and apps: `run`, `hotRun`, `bootRun`, tasks ending in `Run`, `--continuous`/`-t`) are left out of the hook. Through the build turn they held a slot until stopped, so other agents' builds waited up to 30 minutes; the review found the web dev server denied twice.
- The build-turn rule joins the session-start context as one short line pointing to `taxilane build run -- <command>`. This reverses the earlier decision to leave it out.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `build-turn`: new requirement on redirections: they don't split the command, don't count as build arguments, and the denial quotes them. New requirement: long-running Gradle tasks stay out of the build turn.
- `agent-workflow-guide`: the build-turn rule is in the session-start context.

## Impact

- `core/src/main/kotlin/dev/taxilane/domain/model/ShellCommandSplitter.kt` and its tests in `HeavyBuildCommandTest` (or a new `ShellCommandSplitterTest`).
- `core/src/main/kotlin/dev/taxilane/domain/model/WorkflowRules.kt` and `WorkflowRulesTest`.
- `docs/` pages that describe the build-turn hook or the session-start context, in English and Spanish.
- No change to `taxilane build run`, the slots or the hook's configuration.
