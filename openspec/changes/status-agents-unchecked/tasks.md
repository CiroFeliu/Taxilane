# Tasks

## 1. Regression tests, seen failing first

- [ ] 1.1 In `DetectRunningAgentsUseCaseTest`: `lsof` finding none of the processes that still run fails the detection; processes that all ended, a number reused by another program, a second listing that fails and an `lsof` that succeeds with nothing
- [ ] 1.2 In `DetectAgentsAfterFailedScanTest`: `lsof` finding none keeps the last known agents and the session records
- [ ] 1.3 In `StatusVariantsTest`: every variant but the watch reports the problem, in JSON and as text, also on a timeout, and a scan that works leaves the field out
- [ ] 1.4 `agentsProblem` in the documents `StatusJsonReferenceTest` and `MultirepoJsonSamples` check

## 2. Process scan

- [ ] 2.1 List the user's processes again in `DetectRunningAgentsUseCase` when `lsof` ends with `1` without any requested process

## 3. Status

- [ ] 3.1 `agentsProblem` in `RepositoryStatus`, `statusJson` and `groupStatusJson`, filled by `read`, `readAll` and `GroupStatusCommand`
- [ ] 3.2 The note on standard error, once per run, in `StatusFeed`, `StatusAllCommand` and `GroupStatusCommand`

## 4. Docs and validation

- [ ] 4.1 Update `docs/guide/cli` and `docs/architecture/domain` in both languages
- [ ] 4.2 `./gradlew test koverVerify`, `./gradlew detekt detektBaselineCheck` and `RatchetTest` against `origin/develop`, through `taxilane build run`
- [ ] 4.3 `code-review high` on the uncommitted change, and fix what holds up
