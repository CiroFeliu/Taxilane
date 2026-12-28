# Tasks

## 1. Claude Code's executable (#565)

- [ ] 1.1 Add `isClaudeExecutable` to `core/domain/model` with its unit tests (plain name, `claude.exe`, both separators, `claude/versions/<version>`, other programs); verified by `./gradlew :core:test`
- [ ] 1.2 Use it in `isLiveClaudeProcess` and in `claudeAncestorPid`; verified by the failing tests "a running claude counts when its executable is the versioned file of the native installation" (`ClaudeProcessTest`) and "the Claude process is found when its executable is the versioned file of the native installation" (`HerdrHookTimingTest`) passing, plus a `claude.exe` case for `claudeAncestorPid`

## 2. SessionStart after a compaction (#566)

- [ ] 2.1 Make `hookSessionStart` start the clear unless `source` is `compact`, without growing `TaxilaneCli.kt`; verified by "session-start after a compaction leaves the live session's Herdr pane alone" passing and by tests that `clear` and a missing `source` still start the clear

## 3. Sequence at arrival (#567)

- [ ] 3.1 Pass the arrival time to `hookAgentState` from the dispatch line and use it as the report's sequence; verified by "a slow hook of an older event doesn't outrank the report of a newer one" passing

## 4. A newer report takes over the watch (#568)

- [ ] 4.1 Add `herdrWatches` to `TaxilaneFiles` and `HerdrWatchClaims` over `FileManager` with unit tests on `InMemoryFileManager` (claim, higher claim kept, newer seen, release only by the owner, failing reads and writes); verified by `./gradlew :core:test`
- [ ] 4.2 Make `HerdrAgentStateReporter` claim when a watch starts, stop a watch that sees a newer claim before it lists processes, and release when it ends; rewrite `RepeatedBackgroundWatchTest` with one reporter per report over a shared `InMemoryFileManager`; verified by "a second Stop still in background takes over the watch of the first" passing
- [ ] 4.3 Wire the claims in `herdrStateHook` and update the other constructions of the reporter; verified by `./gradlew :cli:test`

## 5. Docs and checks

- [ ] 5.1 Update `docs/architecture/cli.md` and `docs/architecture/infrastructure.md` and their `.es.md` (sources of `session-start`, sequence at arrival, the watch file, the executable rule); verified by `mkdocs build --strict`
- [ ] 5.2 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`; verified by all of them passing

## Workflow follow-up

- Run `code-review high` on the uncommitted change and fix what holds up.
- Archive the change and check the roadmap.
- Open the pull request against `develop` with `Closes #565`, `Closes #566`, `Closes #567` and `Closes #568`, and move the issues to In review.
