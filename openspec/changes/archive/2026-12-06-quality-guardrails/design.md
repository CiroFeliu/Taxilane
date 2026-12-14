# Design

## Context

The architecture tests in `core/src/test/kotlin/dev/taxilane/architecture/` scan the Kotlin sources of the three modules as text (`SourceTree`, `KotlinSourceScanner` separating code, comments and literals) and check them against exception lists in `ArchitectureExceptions.kt` that must match the code exactly.
Measured on `develop` at `5ee6aad7`, the debt the new rules would find today:

| Rule | Current cases |
|---|---|
| Caps more than 10 lines over the file | `TaxilaneCli.kt` (27), `MachineResources.kt` (32), `AppContainer.kt` (19), `WorktreeBoard.kt` (18), `ProjectConfigViewModel.kt` (12) |
| Runner vocabulary in worktree models | `Worktree` (`pods`, `flutter`, `node`, `python`), `WorktreeRemoval` (`herdrFailure`, `orcaFailure`, `herdrAppFailure`, `avds`, `compose`), `CleanupReport` (`herdrFailures`, `orcaFailures`, `herdrAppFailures`, `deletedAvds`, `avdFailures`, `composeDown`, `composeUnavailable`, `composeResources`) |
| Runners built outside the engine | `TaxilaneCli.kt`, `AppContainer.kt` |
| Use case constructors with defaults | 51 of 119 use cases (from 1 parameter to 11 in `RemoveWorktreeUseCase` and `CleanUpWorktreesUseCase`; many are clocks, pauses and dispatchers) |
| Untyped throws in use cases | `MigrateLegacyLeftoversUseCase.kt`, `WorktreeCreation.kt` (`IOException`), `PrepareCocoaPodsUseCase.kt` (`IllegalStateException`), `ConfigureMultirepoUseCase.kt`, `CreateWorktreeFromBranchUseCase.kt` (`require`) |
| Spanish text outside translations | 4 messages in `FakeFileManager.kt` and `FakeProvisioningRecordStore.kt`; `TourScript.kt` names the language "(español)" on purpose |
| Legacy `FakeFileManager` | used by 99 test files |

There is no linter today. Kotlin is 2.4.21; the latest detekt releases are `1.23.8` (built on Kotlin 2.0) and `2.0.0-alpha.7` (group `dev.detekt`, K2-based).
`FakeGitRepositories` already models repository state for `worktree list/add/remove`, `show-ref`, `rev-parse`, `status`, `rev-list`, `config --get-regexp`, `branch -d/-D` and `fetch`, but answers success to any other command and `abc123` to `rev-parse --verify` of a non-ref.

## Goals / Non-Goals

**Goals:**

- Every kind of debt the review found that can be detected mechanically fails the build when a change adds more of it.
- Every barrier is a ratchet: the existing cases are listed, and the list can only shrink.
- Fakes the domain tests lean on are checked against the real adapters.

**Non-Goals:**

- Paying off the listed debt: shrinking `TaxilaneCli.kt`, unifying runner wiring, a worktree attachment abstraction, removing use case defaults, typed `Result` errors, splitting the use case package. Each goes to its own issue (see "Follow-up issues").
- Migrating the 100 tests off `FakeFileManager`.
- Teaching the git fake ignore patterns (`git ls-files --others --ignored`): the contract makes it possible, but it is debt 6.1 of the review and its own issue.
- Formatting checks.
- Rules for things that need judgement: naming (`secretFiles`), near-duplicate functions, double coverage between tests.

## Decisions

### Process rule next to the regression test rule

`AGENTS.md`'s "Tests" section gets a sibling rule: a fix of a design problem leaves a barrier (an architecture test, a linter rule, a contract test, or a cap that only goes down) or its `design.md` explains why it can't be automated.
It goes in `AGENTS.md` because it is a rule for whoever makes the change; `docs/process/openspec.md` (both languages) gets one line pointing at it where the design document is described, so humans find it too.

### Caps follow the file down, with a 10-line margin

A capped file more than 10 lines under its cap fails until the cap equals its length.
Alternatives: an exact cap (every line removed forces an edit to `FILE_LENGTH_CAPS`, so two pull requests that touch the same big file always conflict on its cap line), or a percentage (2% of 3,336 lets `TaxilaneCli.kt` lose 66 lines unnoticed).
10 lines absorbs the small back-and-forth of parallel changes and still forces any real shrink to be recorded.
This change lowers the five caps that already fail, to the files' current lengths: lowering caps is allowed and is data, not debt payment.

### A ratchet check against the base branch

"A cap is never raised" and "no file is added to the caps" are today enforced only by review, and a detekt baseline can be regenerated to swallow new findings.
`RatchetTest` (in the architecture package) runs only when `RATCHET_BASE_REF` is set: it reads the base's `ArchitectureExceptions.kt` and each module's `detekt-baseline.xml` with `git show <ref>:<path>` and fails on a raised or added cap and on a new baseline `<ID>`.
CI sets `RATCHET_BASE_REF=origin/${{ github.base_ref }}` on pull requests, after fetching that branch (`git fetch --depth=1 origin <base>`); on pushes the step prints that there is no base and skips. The variable is declared as an input of `core`'s test task, so Gradle doesn't report the test up to date when it changes.
Exception lists of the other rules are not ratcheted against the base: `AGENTS.md` allows a new entry with its reason in the change's `design.md`, which a text comparison can't check.
Alternatives: a shell script (works only on Unix runners and outside the tests' reporting), or a stored count per baseline (says how many, not which, and the count itself could be raised).

### detekt with a baseline per module, no formatting

detekt `2.0.0-alpha.7` (group `dev.detekt`, built on Kotlin 2.4.10) runs on `core`, `cli` and `desktopApp`, applied from the root build to every Kotlin JVM module, with `buildUponDefaultConfig` and one `config/detekt/detekt.yml`. `1.23.8` wasn't needed: the alpha parses and type-resolves this code base.
The configuration only overrides what isn't a design concern here: `MaxLineLength` and `StringShouldBeRawString` are off (there is no formatting policy), and `FunctionNaming` ignores `@Composable` functions, which are PascalCase by convention.
detekt runs with type resolution, one task per source set (`detektMain`, `detektTest`, `detektTestFixtures`, `detektE2eTest`), gathered by a `detektAll` task per module; the plain `detekt` task is disabled and only depends on `detektAll`, so `./gradlew detekt` still does the right thing. The plain task was the first plan, but without types detekt silently skips `LongParameterList` and `UnsafeCallOnNullableType`, the rules closest to the review's findings (13-parameter functions, `!!`).
Code that relies on compiler plugins (kotlinx.serialization's generated `serializer()`, Compose) shows unresolved references to detekt's analysis, so type-based rules may miss findings in those spots. The result is deterministic, so baselines stay stable; syntactic rules are unaffected.
Each module keeps one baseline file per source set at its root (`detekt-baseline-main.xml`, `detekt-baseline-test.xml`…), the names detekt derives from the configured `detekt-baseline.xml`, generated once in this change.
detekt ignores stale baseline entries, so the `detektBaseline<SourceSet>` tasks write into `build/detekt/fresh-baselines/` instead of the committed files, and a `detektBaselineCheck` task per module (a dependency of `check`) fails naming every committed entry missing from the fresh baseline. With detekt failing on new findings, the committed baselines then equal the current findings, and the ratchet check stops them from growing. A baseline is never regenerated over the committed one: fixed findings are removed from it by hand.
No ktlint: the review's debt is design, not formatting, and a formatting baseline over 68,000 lines would hold thousands of entries that churn with every edit and hide the design findings. Formatting can be its own change if it ever matters.

### Exception lists for the new rules, not tasks parked on issues

The rules that would fail today are introduced with exception lists matching today's code exactly (the table in Context), in `ArchitectureExceptions.kt`, with the same stale-entry checks as the existing lists.
Alternative: keep each rule as a task to enable when its issue is fixed. Rejected: until then the rule stops nothing, and the same kind of debt keeps arriving (the review found runner fields added one runner at a time).
Each list names, in this design, the issue that empties it (see "Follow-up issues"), so removing the last entry and resolving the issue go together.

### How each rule detects its case

All rules work on the scanned code (comments and literals separated), like the existing ones.

- **Worktree model vocabulary**: the checked models are a fixed set (`Worktree`, `WorktreeRemoval`, `ProvisionedFiles`, `CleanupReport`), found by declaration name in `core`'s domain. The words come from the domain's own enums, read by reflection from the test (`RunnerId`, `SuggestedProvider`, `Stack`), split into lower-case words (`herdr`, `orca`, `ios`, `simulator`, `docker`, `compose`…), plus a short fixed list for platforms no enum names (`pods`, `cocoapods`, `avd`). A property matches when one of its camel-case words, or one of its type's, is in the vocabulary. Exceptions are `Model.property` pairs. Reading the enums means a new runner or provider joins the vocabulary by itself.
- **Runner construction**: runner classes are the production classes whose declaration lists the `AgentRunner` port as a supertype; a construction is the class name followed by `(` outside its own declaration and imports. Allowed in `dev.taxilane.engine`; exceptions are file paths.
- **Use case defaults**: the primary constructor of each `class …UseCase` in the use case package is read with balanced parentheses, and its top-level parameters with `=` are counted. Exceptions map a use case to its count; the initial list was measured with this parser, after a first rough count with a single-line regex had found only 30. The architecture tests check that the parser handles defaults containing parentheses, lambdas and generic types.
- **Typed throws**: `throw` followed by a constructor call (`Name(` or `Name.Sub(`) must name a class in a sealed hierarchy rooted in `core` (sealed classes that extend `Exception`, collected from the sources with their subclasses). `throw` followed by any other expression is a rethrow and is ignored. Calls to `error(`, `check(`, `require(`, `checkNotNull(`, `requireNotNull(` count only as bare calls (not after `.`, not a local `fun check` declared in the same file). Exceptions are file paths.
- **Spanish text**: a literal matches when it contains `ñ`, `¿`, `¡` or an accented vowel, or one of a short list of Spanish words that aren't English (`del`, `los`, `las`, `una`, `para`, `con`, `que`, `fallida`, `fallido`, `está`, `fichero`, `ficheros`, `carpeta`, `rama`, and the pairs `de la` and `en el`), matched as whole lower-case words not joined to a hyphen. Single `de`, `la` and `el` are left out because they appear in English text as flags (`ls -la`), locale codes and path segments. Measured on today's code it finds only the five literals in the table. Exceptions are `path` plus the literal's text, with a reason; `TourScript.kt`'s "(español)" is the only one. Test sources are excluded because they assert Spanish translations; `ui/i18n` reuses the existing exempt folder.
- **Legacy fake cap**: counts test and test fixture files that reference `FakeFileManager`, against `LEGACY_FILE_MANAGER_FAKE_USERS = 99`, failing above it and when the count drops below it.

### Contract batteries as abstract test classes

`FileManagerContract` is an abstract class in `core/src/test` with the scenarios as tests and two abstract members: the file manager under test and a root folder. `NioFileManagerContractTest` runs it on a temporary folder; `InMemoryFileManagerContractTest` on the in-memory fake. The battery sets up its state only through the port (`writeText`, `createSymbolicLink`, `copy`) and one extra `createDirectory` on a small test-only seeding interface both sides implement, since the port has no way to create an empty folder.
`InMemoryFileManager` (in `core/src/testFixtures`) holds one tree of nodes (folder, file with content, link with target) and answers everything from it, including `isInside` (normalized path and resolved links) and `listTree`. Failure injection (`failCopyFor`, `failWrites`, `symbolicLinksSupported`) is kept as explicit options, since tests need it and real disks can't produce it on demand. Paths use `/`; the Windows path cases stay covered by `NioFileManagerTest`.
`GitContract` does the same for git: the battery runs commands through a `ShellCommandExecutor` against a temporary repository built by the battery itself, once with `ProcessBuilderShellCommandExecutor` and real git (forced to English as `GitLocale` does) and once with `FakeGitRepositories` seeded with the equivalent state. It compares exit codes and the parsed output the domain uses (the porcelain worktree list, the checked-out-branch classification), not raw text.
`FakeGitRepositories` stops answering success to commands it doesn't model and fails naming the command, as the spec asks; its `rev-parse --verify` of a non-ref answers what real git does in the battery. Making it fail on unmodelled commands showed which commands its users relied on getting a silent success for: `git config <key> <value>` and `--get`/`--bool`, `merge-base` and `merge-base --is-ancestor`, `log -1` and `reflog show`. They are now modelled explicitly: config is a map (base branches keep going to `recordedBases`), `--is-ancestor` succeeds only for branches recorded as merged, and `log`/`reflog` answer an empty success as before, now on purpose. The battery also showed that real git lists worktrees sorted by path, so the fake does too, and that the executor trims output, so the battery compares trimmed text.
The battery also found a real bug: since git 2.42 the message for a branch checked out in another worktree is `'<branch>' is already used by worktree at '<path>'`, not `is already checked out at`, so creating a worktree of a branch in use reports a generic git failure instead of `BranchAlreadyCheckedOut`. The maintainer chose to fix it in this change: the pattern in `WorktreeCreation.kt` accepts both messages, a regression test in `CreateWorktreeFromBranchUseCaseTest` covers the new one, the fake answers with git's current message, and the battery's scenario runs the domain's own classifier against real git, so the next wording change fails the battery instead of reaching users.
`FakeFileManager`'s and `FakeProvisioningRecordStore`'s Spanish messages are translated as part of this work, since the English text rule would otherwise list them as exceptions in the same change that touches those fakes.

### Release process

`docs/process/release.md` and `.es.md` get a step 0 before "Create the branch": a design review of what goes into the release since the previous tag, whose findings become issues, possible bugs first. It names no tool or local path; the maintainer's tooling is outside the repository.

### Follow-up issues

Each exception list empties with one issue, to be opened separately by the maintainer:

- Runner wiring in one place (review 1.4): empties the runner construction list.
- Worktree attachments instead of a field per runner (2.1, 2.2): empties the vocabulary list.
- No silent defaults in use case constructors (2.3): empties the defaults list, possibly in several steps, each lowering counts.
- Typed errors in use cases (4.2): empties the untyped throws list.
- Shrink `TaxilaneCli.kt` and the desktop files over 400 lines (1.1, 1.2): lowers caps.
- Git fake with ignore patterns (6.1), and migrating tests to `InMemoryFileManager` (7.1): lowers the legacy fake cap.
- Pay down detekt baselines module by module.

## Risks / Trade-offs

- [detekt is an alpha] → it is pinned in the version catalog; a later alpha or the stable 2.0 can change finding IDs, so a version bump regenerates the fresh baselines and the check shows which entries moved, to be replaced by hand in the same change.
- [The baseline is large and noisy at first] → expected; it only shrinks, and the follow-up pays it down by module. Thresholds stay at detekt's defaults rather than tuned to today's code, so the baseline shows the real size of the debt.
- [Text rules have false positives] → each rule is tested on its own fixtures in `ArchitectureRulesTest`, and every exception carries a reason; the Spanish word list was measured to find nothing legitimate today besides one literal.
- [The ratchet needs the base branch in CI] → the checkout fetches only the base's tip; locally the test is skipped unless `RATCHET_BASE_REF` is set, which `AGENTS.md` documents for running it before a pull request.
- [Contract tests with real git slow the suite or differ across systems] → the git battery uses a handful of commands on a tiny repository and runs on the three systems of the suite; a difference on Windows is a real fake bug to fix, not a reason to skip.
- [Two file manager fakes for a while] → the cap makes the old one only lose users, and `AGENTS.md` says new tests use the in-memory one.
