# Tasks

## 1. Caps that follow the file down

- [x] 1.1 In `FileLength`, fail a capped file over 400 lines that is more than 10 lines under its cap, naming file, length and cap and asking to lower it; cover it in `ArchitectureRulesTest` (11 lines under fails, 10 under passes). Verify: `./gradlew :core:test --tests '*ArchitectureRulesTest*'`.
- [x] 1.2 Lower the caps of `TaxilaneCli.kt`, `MachineResources.kt`, `AppContainer.kt`, `WorktreeBoard.kt` and `ProjectConfigViewModel.kt` to their current lengths. Verify: `RepositoryArchitectureTest` passes.

## 2. detekt

- [x] 2.1 Add detekt to the version catalog and apply it from the root build to every Kotlin JVM module; try `2.0.0-alpha.7` first and `1.23.8` with a pinned Kotlin in the `detekt` configuration second; record the version that runs in `design.md`; if neither runs, stop the detekt tasks and look for alternatives with the maintainer. Verify: `./gradlew detekt` runs on the three modules.
- [x] 2.2 Add `config/detekt/detekt.yml` building on the default config, with only the overrides `design.md` lists. Verify: `./gradlew detekt` reports findings and no formatting rule.
- [x] 2.3 Generate `detekt-baseline.xml` in `core`, `cli` and `desktopApp` and wire them as each module's baseline. Verify: `./gradlew detekt` passes.
- [x] 2.4 Add a `detektBaselineCheck` task per module that regenerates the baseline into `build/` and fails naming committed entries missing from it, and make `check` depend on it. Verify: removing a finding locally without removing its entry makes `./gradlew detektBaselineCheck` fail; restoring it passes.

## 3. Ratchet check against the base branch

- [x] 3.1 Add `RatchetTest` in the architecture package: when `RATCHET_BASE_REF` is set, read the base's `ArchitectureExceptions.kt` and baselines with `git show` and fail on a raised or added cap and on a new baseline `<ID>`; otherwise skip with a message. Put the comparison logic in pure functions tested in a unit test with in-memory texts. Verify: unit test passes; `RATCHET_BASE_REF=origin/develop ./gradlew :core:test --tests '*RatchetTest*'` passes on this branch.
- [x] 3.2 Declare `RATCHET_BASE_REF` as an input of `core`'s test task. Verify: changing the variable reruns the test instead of reporting it up to date.

## 4. New architecture rules

- [x] 4.1 Worktree model vocabulary rule with vocabulary from `RunnerId`, `SuggestedProvider` and `Stack` plus `pods`, `cocoapods`, `avd`; exception list of `Model.property` pairs matching the table in `design.md`; rule tests for a new runner field, a type naming a platform, and a stale entry. Verify: `./gradlew :core:test`.
- [x] 4.2 Runner construction rule (classes implementing `AgentRunner`, allowed in `dev.taxilane.engine`), exception list with `TaxilaneCli.kt` and `AppContainer.kt`; rule tests for a construction outside the engine and a stale entry. Verify: `./gradlew :core:test`.
- [x] 4.3 Use case constructor defaults rule with a balanced-parentheses parameter parser, exception map of the 51 current use cases to their counts; rule tests for defaults with parentheses, lambdas and generics, a grown count and a lowered count. Verify: `./gradlew :core:test`.
- [x] 4.4 Typed throws rule (sealed error hierarchies collected from `core`, rethrows ignored, bare `error`/`check`/`require`/`checkNotNull`/`requireNotNull` calls), exception list with the five current files; rule tests for each scenario of the spec, including a local `check` function. Verify: `./gradlew :core:test`.
- [x] 4.5 English text rule over production sources and `core`'s test fixtures, skipping the `ui/i18n` exempt folder, with an exception for `TourScript.kt`'s "(español)" and its reason; rule tests for an accented literal, a Spanish word without accents, an English literal containing "de" inside a word, and an exempt folder. Verify: `./gradlew :core:test` fails only on the fakes' messages until 5.4.
- [x] 4.6 Legacy fake cap: count test and fixture files referencing `FakeFileManager` against `LEGACY_FILE_MANAGER_FAKE_USERS`, failing above and below; rule tests for both. Verify: `./gradlew :core:test`.

## 5. Contract batteries and coherent fakes

- [x] 5.1 Add `InMemoryFileManager` to `core/src/testFixtures` (one node tree, failure options) and the seeding interface. Verify: compiles; used by 5.2.
- [x] 5.2 Add `FileManagerContract` with the spec's scenarios (copy keeps content, paths and links outside a root, listing, recursive delete, write into missing parents, symbolic links, properties, modification stamps) and run it as `NioFileManagerContractTest` and `InMemoryFileManagerContractTest`. Verify: both pass on macOS locally; CI runs them on Linux and Windows.
- [x] 5.3 Add `GitContract` for the commands `FakeGitRepositories` models, run against real git in a temporary repository and against the fake; make the fake fail on unmodelled commands and align any answer the battery shows different; adjust the four tests that use the fake if needed. Verify: `./gradlew :core:test` on macOS; CI on the three systems.
- [x] 5.4 Translate the Spanish messages of `FakeFileManager` and `FakeProvisioningRecordStore` and fix any test asserting them. Verify: the English text rule passes with only the `TourScript.kt` exception.

## 6. CI

- [x] 6.1 In `.github/workflows/test-suite.yml`, on macOS: run `./gradlew detektAll detektBaselineCheck` after coverage; on pull requests fetch the base branch tip and run the ratchet test with `RATCHET_BASE_REF=origin/<base>`; on other events print that there is no base and skip. Verify: the workflow on this branch's pull request shows both steps and they pass.

## 7. Documentation and rules

- [x] 7.1 `AGENTS.md`: the design-fix barrier rule next to the regression test rule; new tests use `InMemoryFileManager`; how to run the ratchet locally; detekt in Commands, and that a baseline is never regenerated to add entries. Verify: read through.
- [x] 7.2 `docs/architecture/overview.md` and `.es.md`: the new rules, the cap margin, the ratchet against the base and detekt baselines. Verify: `mkdocs build --strict`.
- [x] 7.3 `docs/process/openspec.md` and `.es.md`: one line pointing at the barrier rule where the design document is described. `docs/process/release.md` and `.es.md`: the design review step before creating the release branch, findings become issues, no tool or path named. Verify: `mkdocs build --strict`.
- [x] 7.4 Check `docs/roadmap.md` and `.es.md` for a section this change affects and update both line by line if so; otherwise leave them. Verify: diff reviewed.

## 8. Validation

- [x] 8.1 Run `./gradlew test koverVerify detektAll detektBaselineCheck` and `openspec validate quality-guardrails --strict`. Verify: all pass.
- [x] 8.2 Run `code-review high` on the uncommitted change, fix what holds up, and rerun 8.1. Verify: findings dealt with and listed in the pull request body when left out.

## Workflow follow-up

- Archive the change with `/openspec-archive-change` before opening the pull request.
- Implementation commit, push, bring the branch up to date with `develop`, and open the pull request against `develop` assigned to the maintainer.
- The maintainer opens the follow-up issues listed in `design.md`.
