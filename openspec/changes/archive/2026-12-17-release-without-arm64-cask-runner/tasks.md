# Tasks

## 1. Verdict script

- [x] 1.1 Add the JSON fixtures in `.github/smoke/fixtures/verdict/` and `.github/smoke/smoke-verdict-test.sh`, covering the seven cases in the design, and verify the test fails before the script exists
- [x] 1.2 Add `.github/smoke/smoke-verdict.sh` and verify `.github/smoke/smoke-verdict-test.sh` passes locally
- [x] 1.3 Run the test from the `Static analysis` job of `.github/workflows/test-suite.yml` and verify with `actionlint`, if installed, that the workflow is valid

## 2. Release workflow

- [x] 2.1 Add the `smoke-test-verdict` job to `.github/workflows/release.yml` and make `create-release` depend on it, and verify the job graph with `actionlint`, if installed, and by reading it
- [x] 2.2 Give `attest-assets`, `publish-release` and the three `update-*` jobs explicit `!cancelled()` and `result == 'success'` conditions, and verify that each job checks every job it needs
- [x] 2.3 Document the verdict and the explicit conditions in `docs/process/release.md` and `docs/process/release.es.md`, and verify `mkdocs build --strict` passes

## 3. Integration

- [x] 3.1 Run `.github/smoke/smoke-verdict.sh` on the jobs of the failed 1.4.0 run (`gh api` on run 50000382522 with `filter=latest`) and verify it passes and prints the warning

## Workflow follow-up

- Archive the change, then open the pull request against `release/1.4.0`.
- After it merges, open a new `release/1.4.0` → `main` pull request; its merge starts the `Release` run that publishes 1.4.0.
- Back-merge `release/1.4.0` into `develop`.
