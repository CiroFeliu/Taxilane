# Tasks

## 1. Scope script

- [ ] 1.1 Add the regression cases to `docs-only-test.sh` (a long list through the command in `tests.yml`, each guide page alone, a guide page with other documentation) and see them fail
- [ ] 1.2 Read the whole input and answer `false` for the pages a test reads in `docs-only.sh`; verify with `.github/tests/docs-only-test.sh` and shellcheck

## 2. Barrier

- [ ] 2.1 Add the architecture test that compares the script's pages with the ones tests read, with cases for a missing and a leftover page; verify it fails when a page is taken out of the script
- [ ] 2.2 Make the script an input of `core`'s `test` task; verify that editing only the script runs the test again

## 3. Docs

- [ ] 3.1 Update what counts as documentation in `docs/process/release.md` and the architecture rules in `docs/architecture/overview.md`, with their Spanish translations; verify with `mkdocs build --strict`

## 4. Integration

- [ ] 4.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`, and verify they pass
