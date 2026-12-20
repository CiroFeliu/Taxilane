# Tasks

## 1. Scripts

- [x] 1.1 Add `.github/tests/docs-only-test.sh` (each documentation path, Markdown outside `docs/`, code, a mix, an empty list, and look-alikes such as `docs.kt` and `sub/mkdocs.yml`), see it fail, and add `docs-only.sh` until it passes
- [x] 1.2 Add `.github/tests/tests-verdict-test.sh` (the two combinations that pass; suite failed, cancelled, or skipped without being documentation only; scope failed or cancelled), see it fail, and add `tests-verdict.sh` until it passes

## 2. Workflow

- [x] 2.1 In `tests.yml`, remove `paths-ignore` and add the scope job, the condition of the suite and the `Tests verdict` job; `actionlint` passes
- [x] 2.2 Run the scope job's git command on the merge commits of a documentation-only pull request (#445), one with code (#462) and a local commit that moves a source into `docs/`; only the first is documentation only

## 3. Documentation

- [x] 3.1 Describe in `docs/process/branching.md` and `.es.md` the rule of `develop`, the `Tests verdict` check, how to update a pull request (Dependabot's included), what isn't held and the administrator's bypass
- [x] 3.2 Update in `docs/process/release.md` and `.es.md` what documentation-only pull requests skip; `mkdocs build --strict` passes

## 4. Verification

- [x] 4.1 `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass

## Workflow follow-up

- `code-review high` on the uncommitted change, fixing what holds up.
- Archive with `/openspec-archive-change`, then the implementation commit and push, the update with `develop`, the pull request to `develop` with `Part of #466`, and the issue to In review. On that pull request, `Tests verdict` appears with that exact name and passes.
- After the merge, the steps 2 to 4 of the design's migration plan. The ruleset is only created with the maintainer's confirmation.
