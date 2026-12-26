# Tasks

## 1. Barrier

- [ ] 1.1 Share the check of `UseCaseDefaults` with a rule for the engine, its ports, its options, launchers and runners, which fails when one of the three named classes isn't found; `DesignRulesTest` covers a new default, a grown, a lowered and a stale count, and a missing class
- [ ] 1.2 Add the rule to `RepositoryArchitectureTest` with an empty list, and see it fail naming today's defaults
- [ ] 1.3 Read `ENGINE_DEFAULT_EXCEPTIONS` in the ratchet; `RatchetRulesTest` covers a raised count, an added class and a list missing in the base

## 2. Engine

- [ ] 2.1 Remove the defaults of `EnginePorts` and add its ports to `fakeEnginePorts` and `cliEnginePorts`; the three modules' tests compile and pass
- [ ] 2.2 Require `reportDiagnostic` and the engine's options, and add `fakeEngineOptions` to the test fixtures; the three modules' tests compile and pass

## 3. Launchers and runners

- [ ] 3.1 Add a test to `AgentRunnerFactoryTest` that Orca's launcher gets the factory's start timeout and shell, and see it fail
- [ ] 3.2 Require focus, timeout, naming, process check and shell in the launchers, and everything in the runners; pass them from `AgentRunnerFactory`, and the test of 3.1 passes
- [ ] 3.3 Require the launcher in the three Herdr use cases and remove their entries from `USE_CASE_DEFAULT_EXCEPTIONS`; their tests pass
- [ ] 3.4 List the defaults kept in `ENGINE_DEFAULT_EXCEPTIONS` with the counts of design.md; `RepositoryArchitectureTest` passes

## 4. Documentation

- [ ] 4.1 Add the rule, its list and the ratchet to `docs/architecture/overview.md` and its Spanish translation; `mkdocs build --strict` passes

## 5. Verification

- [ ] 5.1 `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass

## Workflow follow-up

- `code-review high` on the uncommitted change, fixing what holds up.
- Archive. The roadmap's item on emptying the exception lists stays, since the use cases' list isn't empty.
- Implementation commit and push, update with `develop`, and pull request to `develop` with `Closes #522`.
