# Tasks

## 1. Configuration check

- [x] 1.1 Add the `sonarConfigCheck` task to the root `build.gradle.kts` (reads the dump named by `sonar.scanner.internal.dumpToFile`, fails on a missing property, a missing dump or any missing `sonar.sources`/`sonar.tests` path, runs after `sonar`), and verify it passes on the current build with the workflow's command run locally without `SONAR_TOKEN`
- [x] 1.2 Verify the task fails on the build from before #376 (`git show 86ba5877^:build.gradle.kts` in a scratch copy of the root script, restored afterwards) and that its message names `:cli.sonar.tests` and `:core.sonar.tests` with `src/test/java`
- [x] 1.3 Add `.github/workflows/sonar-config.yml` (pull requests to `develop` and `epic/**`, path filter from design.md, no secrets, `contents: read`, `persist-credentials: false`, `ubuntu-latest`) and verify it parses with `actionlint` if installed, otherwise by reading it against `docs.yml`'s path filter syntax
- [x] 1.4 Document the check in `docs/process/quality-dashboard.md` and `docs/process/quality-dashboard.es.md` (what triggers it, that it has no secret, the local command) and verify `mkdocs build --strict` passes

## 2. Duplication exclusions

- [x] 2.1 Add `sonar.cpd.exclusions` for the translation tables and `CliHelp.kt` to the root `sonar { }` block and verify the configuration dump shows it for every module
- [x] 2.2 Document the exclusion and its reason in the "What it shows" section of both quality dashboard pages and verify `mkdocs build --strict` passes

## 3. Integration

- [x] 3.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`, and verify all pass

## Workflow follow-up

- Run `code-review high` on the uncommitted change and fix what holds up.
- Archive the change, check the roadmap (`docs/roadmap.md` and `.es.md`), commit, push, bring the branch up to date with `develop` and open the pull request with base `develop` and assignee `CiroFeliu`.
- After merge, check on the dashboard that duplicated lines dropped by about 3,850.
