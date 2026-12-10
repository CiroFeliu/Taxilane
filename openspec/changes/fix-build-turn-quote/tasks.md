# Tasks

## 1. Regression tests first

- [ ] 1.1 Add failing tests to `HeavyBuildCommandTest` for keywords and grouping (`{ ./gradlew test; } > log`, `if ./gradlew test; then echo ok; fi`, `! ./gradlew test`, `while ./gradlew test; do :; done`), environment assignments (`JAVA_HOME=/opt/jdk ./gradlew test`, `A=1 B=2 time ./gradlew test`) and substitutions as redirection targets (`./gradlew test 2> >(tee err.log)`, `./gradlew test > $(mktemp)`, ``./gradlew test > `mktemp` ``), plus a build inside `<(…)`. Verify: they fail on the current code.
- [ ] 1.2 Add failing tests to `ShellCommandSplitterTest` for process substitutions as words and substitutions as redirection targets. Verify: they fail.
- [ ] 1.3 Add a failing test to `BuildCommandsTest` for the hook's denial with an assignment (`JAVA_HOME=/opt/jdk taxilane build run -- ./gradlew test`). Verify: it fails.

## 2. Implementation

- [ ] 2.1 `ShellCommandSplitter`: record each word's offset in the segment text; read `<(…)`/`>(…)` as one word, and `$(…)`/backticks as a redirection target, keeping their inner segments. If the file passes its length cap, move code out to a file of its own.
- [ ] 2.2 `HeavyBuildCommand.unwrappedBuilds` returns `UnwrappedBuild(assignments, command)`, dropping leading keywords. Verify: `./gradlew :core:test` passes.
- [ ] 2.3 `buildTurnDenial` writes assignments before `taxilane build run --`. Verify: `./gradlew :cli:test` passes.

## 3. Docs and validation

- [ ] 3.1 Update the `hook build-turn` row in `docs/guide/cli.md` and `docs/guide/cli.es.md`.
- [ ] 3.2 Run `./gradlew test koverVerify detekt detektBaselineCheck` and `./gradlew :cli:e2eTest` through `taxilane build run --`, and the ratchet against `origin/develop`. Verify: all pass.
