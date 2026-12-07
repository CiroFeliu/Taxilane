# Proposal

## Why

A read-only design review of `develop` found that what has an automatic barrier (layers, ports, argv, no comments, file length, coverage) has not degraded, while the debt sits exactly where no barrier watches: caps that nothing pushes down, runners wired twice, use cases with silent defaults, untyped throws, central models growing a field per runner, Spanish text in code, and fakes whose state can be impossible.
This change adds those barriers so new debt of these kinds fails the build; it does not pay off the existing debt, which goes to separate issues and is listed here only as explicit, shrinking exceptions.

## What Changes

- A process rule in `AGENTS.md`: every fix of a design problem leaves a barrier (architecture test, linter rule, contract test, or a cap that only goes down), or its `design.md` explains why it can't be automated, the same way every bug fix comes with its regression test.
- Length caps only go down: a capped file more than 10 lines under its cap fails the tests until the cap is lowered to its length. The five caps that are already more than 10 lines too loose are lowered in this change.
- A ratchet check on pull requests compares the change with its base branch and fails when a length cap is raised or added, or when a detekt baseline gains an entry.
- detekt runs on `core`, `cli` and `desktopApp` with one baseline per module, in the macOS job of the test suite. A baseline entry that no longer matches a finding fails, so baselines describe the current code exactly and can only shrink. No ktlint and no formatting rules.
- New architecture rules, each with an exception list that must match the code exactly and only shrinks:
  - the worktree models (`Worktree`, `WorktreeRemoval`, `ProvisionedFiles`, `CleanupReport`) name no concrete runner or platform;
  - agent runners are constructed only in the engine;
  - use case constructors have no default values;
  - use cases throw only typed domain errors (no `IOException`, `IllegalStateException`, `error`, `check` or `require`);
  - no Spanish text in string literals of production code and test fixtures, outside the translation tables.
- Contract tests: one battery of `FileManager` behaviour that runs against `NioFileManager` on a temporary folder and against a new coherent in-memory fake (`InMemoryFileManager`), and one battery of the git commands `FakeGitRepositories` models that runs against it and against real git in a temporary repository. `FakeFileManager` stays for the tests that use it today, with a cap on how many test files use it that only goes down. Its Spanish messages are translated.
- Fix found by the git contract: since git 2.42 a branch checked out in another worktree is reported as `already used by worktree`, which Taxilane didn't recognise, so creating a worktree of a branch in use showed a generic git failure instead of saying where the branch is checked out.
- Release process docs (English and Spanish): before preparing a release, a design review of what goes in, whose findings become issues.

## Capabilities

### New Capabilities

- `static-analysis`: detekt on every module, its per-module baselines that only shrink, and the check that no change adds to them.
- `test-double-contracts`: contract batteries shared by fakes and the real adapters, so a fake can't drift from the behaviour it stands for.

### Modified Capabilities

- `architecture-rules`: length caps that must follow the file down and are never raised against the base branch; new rules for the worktree models' vocabulary, where runners are constructed, use case constructor defaults, typed throws in use cases, Spanish text, and the use of the legacy `FakeFileManager`.
- `continuous-integration`: the macOS job also runs detekt, and pull requests run the ratchet check against their base branch.

## Impact

- `core/src/test/kotlin/dev/taxilane/architecture/`: new rules, exception lists and the ratchet check.
- `core/src/testFixtures`: new `InMemoryFileManager`; `FakeFileManager` messages in English.
- `core/src/test`: contract batteries for `FileManager` and git.
- Gradle: detekt plugin in the root and the three modules, `config/detekt/detekt.yml`, one `detekt-baseline.xml` per module, a task that checks baselines for stale entries.
- `.github/workflows/test-suite.yml`: detekt step and ratchet step on macOS; base branch fetched on pull requests.
- `AGENTS.md`, `docs/architecture/overview.md` and `.es.md`, `docs/process/release.md` and `.es.md`, roadmap if affected.
- Production code changes only in `WorktreeCreation.kt`, for the fix above; the caps and exception lists live in test sources.
