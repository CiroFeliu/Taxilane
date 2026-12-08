# Tasks

## 1. Redirections in the splitter

- [ ] 1.1 Add failing tests to `core/src/test/kotlin/dev/taxilane/domain/model/HeavyBuildCommandTest.kt` for every scenario of the new `build-turn` requirement on redirections: `./mvnw -q test 2>&1 | tail -30` flags `./mvnw -q test 2>&1`; `./gradlew test --console=plain > test.log 2>&1; echo done` flags the build with both redirections; `./gradlew tasks --all -q 2>&1 | grep sonar`, `./gradlew tasks > tasks.txt`, `./gradlew --stop 2>&1` and `./gradlew help &> out.txt` aren't flagged; `docker image rm alpine >/dev/null 2>&1; ./gradlew test` and `sleep 1 & ./gradlew test` flag `./gradlew test`; `./gradlew test >&2`, `./gradlew test 2>>err.log` and `./gradlew test < /dev/null` keep the redirection in the quoted text. Verify: they fail on the current code.
- [ ] 1.2 Teach `core/src/main/kotlin/dev/taxilane/domain/model/ShellCommandSplitter.kt` the redirection operators (`&>>`, `&>`, `>>`, `>|`, `>&`, `<>`, `<&`, `>`, `<`, with an optional leading file descriptor that is a whole word), keeping operator and target in the segment text and out of `words`, and `&` a separator only outside a redirection. Keep `<<`/`<<<` as they are. If the file passes its length cap, move the redirection lexing to a file of its own. Verify: `./gradlew :core:test --tests '*HeavyBuildCommandTest'` passes, existing scenarios included.

## 2. Build-turn rule in the session start

- [ ] 2.1 Change `WorkflowRulesTest` so the build-turn rule is expected in the session-start rules of every context and the twelve-line cap still holds. Verify: it fails.
- [ ] 2.2 Set `inSessionStart = true` and a short `sessionStartText` on `resources.build-turn` in `core/src/main/kotlin/dev/taxilane/domain/model/WorkflowRules.kt`. If the richest context passes twelve lines, record in `design.md` which rule moves back to the guide and why. Verify: `./gradlew :core:test --tests '*WorkflowRules*'` passes.

## 3. Docs and validation

- [ ] 3.1 Update the docs pages that describe the build-turn hook's parsing and the session-start context (`docs/**/*.md` and their `.es.md`), found with `grep -rl "build turn\|session start" docs`.
- [ ] 3.2 Run `./gradlew test koverVerify detekt detektBaselineCheck` through `taxilane build run --` and the ratchet against `origin/develop`. Verify: all pass.
- [ ] 3.3 Replay the 32 denied commands from the review through the built CLI's `hook build-turn` and check only `./gradlew tasks --all -q 2>&1 | grep …` changes from denied to allowed, and every denial quotes a runnable command. Verify: the list matches.
