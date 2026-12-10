# Tasks

## 1. Workflow

- [x] 1.1 Move the `Static analysis` and ratchet steps of `.github/workflows/test-suite.yml` into a new `static-analysis` job on `ubuntu-latest`, with the same checkout ref, Java, Gradle cache rule and `BASE_REF`, and verify it with `actionlint`
- [x] 1.2 Verify `tests.yml` and `release.yml` call the reusable workflow unchanged and that `release.yml`'s `package` still needs the whole suite

## 2. Docs

- [x] 2.1 Name the new job in `docs/process/release.md`, `docs/architecture/overview.md` and their Spanish translations, and verify `mkdocs build --strict` passes

## Workflow follow-up

- Run `code-review high` on the uncommitted change and fix what holds up.
- Archive the change, commit, push, bring the branch up to date with `develop` and open the pull request with base `develop` and assignee `CiroFeliu`.
- On the pull request's run, verify that the macOS job and the `Static analysis` job pass and record their durations in the pull request.
