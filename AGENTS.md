# AGENTS.md

Style and documentation guidelines for AI agents working in this repository. **This is not project documentation** — that's what `docs/` is for (architecture, decisions, process). This file is the single source of guidelines; `CLAUDE.md` and any other tool-specific file redirect here instead of duplicating content.

Don't load all of `docs/` into context by default: search for the specific page you need (`docs/architecture/*.md`, `docs/decisions/index.md`, `docs/process/openspec.md`) only when the task requires it.

## Code style

- **All code is written in English**: identifiers and commit messages. Spanish is reserved for the Spanish translation of `docs/` and conversation with the user.
- Use cases return `Result<T>` with typed errors (`sealed class WorktreeError`), never untyped exceptions surfaced to the caller.
- Shell commands are run as **argv** (`listOf("git", ...)`), never as a string for a shell to parse.
- The domain depends on ports (`ShellCommandExecutor`, `FileManager`), never directly on concrete implementations.
- Code compiles without warnings: every compiler warning is an error in every module. Tests may use `ExperimentalCoroutinesApi` APIs without `@OptIn`; production code may not.
- **Never use company identifiers** (internal repo names, task prefixes, etc.) in code, tests, or examples. Use generic placeholders (`~/projects/main-repo`, `TASK-123`).

## Tests

- Every bug fix comes with a regression test, written first and seen failing so it reproduces the bug before the fix makes it pass.
- A bug that shows only in the installed app also leaves a check in the packaged smoke test (`.github/smoke/`), see `docs/process/release.md`.
- Every fix of a design problem leaves a barrier that stops it coming back: an architecture test, a detekt rule, a contract test, or a cap that only goes down. When it can't be automated, your change's `design.md` says why.
- New tests use `InMemoryFileManager`, never `FakeFileManager`: its cap of users in `ArchitectureExceptions.kt` only goes down. When you touch a test that uses the old fake, consider moving it and lowering the cap.
- A fake that stands for a real adapter runs the same contract battery as the adapter (`core/src/test/kotlin/dev/taxilane/contract/`). When you teach a fake something new, add the scenario to the battery so the real adapter checks it too.

## Architecture rules

- The tests in `core/src/test/kotlin/dev/taxilane/architecture/` enforce the layering, composition roots, no comments, no invisible characters, argv commands, the file length cap and the design rules (worktree models, runner wiring, use case defaults, typed throws, discarded failures, English text) described in `docs/architecture/overview.md`.
- When one fails, fix the code: move the declaration to the right package, take the system behind a port, or split the file.
- Never add an entry to an exception list in `ArchitectureExceptions.kt` without its reason in your change's `design.md`. When your change fixes a listed case, remove its entry.
- A code file's length cap is never raised, and no file is added to the caps. A capped file that ends up more than 10 lines under its cap fails until you lower the cap to its length. When your change doesn't fit, move code out of the file in the same change: new commands, parsers, readers and texts go in files of their own, with only a dispatch line in the shared file. "Splitting is out of scope" is not a reason.
- When you resolve a conflict in `FILE_LENGTH_CAPS` after merging the base branch, keep the base's caps and move code out of any file that no longer fits.
- Folders of pure data that grow with every feature (the desktop app's translation tables in `ui/i18n`) are exempt as a whole in `FILE_LENGTH_EXEMPT_FOLDERS`. A new exempt folder needs its reason in your change's `design.md`, and never holds logic.

## Static analysis

- detekt runs with type resolution on every module (`./gradlew detekt`), with the configuration in `config/detekt/detekt.yml` and one baseline per module and source set (`<module>/detekt-baseline-<sourceSet>.xml`).
- A baseline is never regenerated over the committed one: a new finding is fixed, not added. When you fix a finding, remove its entry by hand; `./gradlew detektBaselineCheck` names the entries no finding matches any more.
- Don't change `detekt.yml` to silence a finding without its reason in your change's `design.md`.
- Before opening a pull request, run the ratchet against its base: `RATCHET_BASE_REF=origin/develop ./gradlew :core:test --tests 'dev.taxilane.architecture.RatchetTest'`. It compares with the merge-base of your branch and that base, so what the base tightened since is not reported until you merge it, and it needs the full history. It fails when a length cap was raised or added, a use case's default count, a file's count of discarded failures or the legacy fake's cap grew, or a baseline gained an entry.

## Dependencies

- After changing a Gradle dependency or plugin, run `scripts/update-dependency-checksums.py` and commit `gradle/verification-metadata.xml` with the change. Never edit or merge that file by hand.
- Docs dependencies are changed in `requirements-docs.in`; `requirements-docs.txt` is generated from it. Both procedures are in `docs/process/branching.md`.
- When a checksum changes for a version already recorded, stop and report it. Never record the new one.

## Testing integrations with real tools

- Agent sessions usually run inside a Herdr pane and inherit `HERDR_SOCKET_PATH`, so any `herdr` command they run reaches the user's running server, whatever `HOME` says.
- Never run Herdr or Orca commands that write (install, link, unlink, enable, open, close) to explore their behaviour. Read their output with read-only commands (`list`, `--json`, `--help`) and test Taxilane's integration with fakes (`FakeHerdrClient`) and fixtures copied from that output.
- When a fixture needs a state only a write can produce (e.g. a broken plugin), ask the user to reproduce it, or for permission with the exact command and the one that undoes it.

## Coverage

Kover measures line and branch coverage of every module, and `./gradlew koverVerify` (run by the macOS job of the Tests workflow) fails below a module's rules, set in its `build.gradle.kts`.

- Before considering a change done, run `./gradlew test koverVerify`, not only `test`. When a rule fails, find the missed lines and branches with `./gradlew koverXmlReport` (or `koverHtmlReport`) and cover them with tests. Do the same after merging the base branch: code it brings in can break a rule.
- `core` and `cli` must keep 100% of their lines: every production line you add needs a unit test. `core` must also cover every branch: its rule is a maximum of missed branches, the deserializer checks kotlinx.serialization generates for `@Serializable` classes whose fields all have defaults, which no input reaches. A new class like that raises the maximum by one, stated in your change's design. `cli` must keep 100% of its branches too. The lines and branches of the desktop app outside its composables have floors.
- When your change raises a figure past a whole percentage, raise that floor in the same change. Never lower a floor.
- Don't exclude code to meet a rule. The exclusions and their reasons are listed in the archived `coverage-kover` change's `design.md` (`openspec/changes/archive/*-coverage-kover/`); a new one needs its own reason in your change's design.
- Code that depends on the operating system takes it as a parameter (`osName`), so tests cover every system's path on the macOS job.

## How to document

| What you're documenting | Where |
|---|---|
| Architecture, models, system layers | `docs/architecture/` (mkdocs) |
| Design decision for a specific change | The change's `design.md` in OpenSpec (`openspec/changes/<name>/`) |
| Decisions predating OpenSpec (historical) | `docs/decisions/index.md` — don't edit old entries, read-only |
| Work process (how work is planned, how PRs are done, etc.) | `docs/process/` (mkdocs) |
| Style/behavior guidelines for AI | This file |

Rules:

- `docs/` (mkdocs) is for humans: it explains the *what* and *why* of the system, without single-session jargon. It's bilingual: English is the default (`page.md`) and every page has its Spanish translation (`page.es.md`); update both when you change one.
- This file (`AGENTS.md`) is for agents only: style and process rules, not project content. If you're going to add an architecture explanation or a decision, it goes in `docs/` or OpenSpec, not here.
- Non-trivial changes are planned with OpenSpec (`/openspec-propose` → `/openspec-apply-change` → `/openspec-archive-change`) before being implemented — see `docs/process/openspec.md`.
- Archive a change (`/openspec-archive-change`) right after its implementation is tested and validated, in the same branch and **before** opening the pull request, so the archive, synced specs and roadmap update ship in that pull request. Don't leave archiving for a follow-up pull request after merge.
- When archiving a change, check whether it affects the roadmap (`docs/roadmap.md` and `docs/roadmap.es.md`) and update both in the same branch. Several pull requests update it at once and Git merges by line, so keep each edit to the lines it's about:
  - One sentence per line. Never append a sentence or a clause to an existing line; add a new line instead.
  - Planned sections aren't numbered, and their order is the priority. Never renumber or reorder the others.
  - Remove only the bullet or the section the change completes.
  - Add the follow-ups the change left out as new bullets in their section, or as a new section placed where its priority goes.
  - Touch "Direction" only when a layer's or runner's status changes (its `Status:` line) or a genuinely new capability needs a bullet of its own. A new detail of an existing capability belongs in the specs and the release notes, not in Direction.

## Commands

```bash
./gradlew :desktopApp:run            # run the app
./gradlew :desktopApp:hotRun --auto  # run with hot reload
./gradlew :cli:run --args="status"   # run the taxilane CLI
./gradlew test                       # run tests for all modules
./gradlew koverVerify                # check every module's coverage rules
./gradlew koverHtmlReport            # coverage report per module in <module>/build/reports/kover/html
./gradlew detekt detektBaselineCheck # static analysis and stale baseline entries
./gradlew :cli:e2eTest               # run only the CLI's end-to-end tests
mkdocs serve                         # serve the docs locally
```

## Issues

- Issues labelled `hand-written` are reserved for the maintainer to implement by hand.
- Agents never plan, implement or pick them from the backlog, even when asked for "the next issue".
- An agent may only review such a change once the maintainer has written it, and only when asked.

## Git

- Don't add the `Co-Authored-By: Claude` trailer (or for any AI) in this project's commits.
- Commit messages are always in English, even though the user converses in Spanish.

### Opening a pull request

Branching model: `docs/process/branching.md`. `main` only receives releases and is never a pull request target for a feature, fix, chore or docs branch.

- Never take the base branch from the "main branch" shown in the session context, and never pass `--base main`. Derive it from where the branch comes from.
- Before `gh pr create`, run `git merge-base --fork-point` or compare `git log --oneline origin/develop..HEAD` with the epic's, and state the base you will use together with the evidence (the branch's parent and what the commits are).
- The base is `develop` by default, or the `epic/<name>` branch when the change was branched from one. A `release/**` branch is the only one allowed to target `main`.
- A fix branched from `release/X.X.X` targets that release branch. The release branch goes back to `develop` through a branch from `develop` that merges it and empties `.github/release-title`, and its pull request is merged with a merge commit, never by squashing, rebasing or cherry-picking (see `docs/process/branching.md`).
- Always pass `--base <branch>` explicitly, never rely on the default.
- If the base is not obvious, ask before creating the pull request. A merged pull request on the wrong branch is not undone by closing it.

## Public repository

This repository (`CiroFeliu/Taxilane`) is **public**: every commit, commit message, PR and issue comment is published permanently, and rewriting history doesn't unpublish it.

- Never commit secrets: the `HOMEBREW_TAP_TOKEN`, `SCOOP_BUCKET_TOKEN` and `WINGET_TOKEN` used by the release workflow (they live only in the repository's Actions secrets), any other token or key, signing material, `.env` files or `local.properties`.
- Never commit a user's local app data: `~/.taxilane/projects.json` and `~/.taxilane/settings.json` contain real filesystem paths and project names. Tests and examples use generic placeholders (`~/projects/main-repo`, `TASK-123`).
- Never commit machine-specific state: absolute paths with a home directory, IDE or tool-local settings (e.g. `.claude/settings.local.json`), logs or build outputs.
- Before committing, review `git diff --staged`, stage explicit paths (no `git add -A` / `git add .`) and add new local or generated files to `.gitignore`.
- If something sensitive was already committed or pushed, stop and report it instead of amending or force-pushing: a leaked secret must be rotated first.
