# Tasks

## 1. Install script

- [x] 1.1 Add `.github/tests/install-komac-test.sh` with a fake `curl` (expected archive, altered archive, failed download, missing argument; `curl` receives `--proto '=https'`) and see it fail
- [x] 1.2 Add `.github/winget/install-komac.sh` with `komac` 2.17.2 and its checksum, read again from the official release, until the test passes and `shellcheck` reports nothing; a real run downloads and verifies the archive

## 2. Check of publishers

- [x] 2.1 Add `.github/tests/action-publishers-test.sh` with the cases of the spec and see it fail
- [x] 2.2 Add `action-publishers.sh` until its test passes, `shellcheck` reports nothing, and running it on the repository names only `winget-releaser`

## 3. Workflows

- [x] 3.1 Replace `winget-releaser` in the `update-winget` job as the design orders it; `actionlint` passes, the publishers check passes, and `WINGET_TOKEN` appears in one step only
- [x] 3.2 Add the job that installs `komac` and prints its version to `release-candidate.yml`, without secrets; `actionlint` passes
- [x] 3.3 Run the check and both tests in the `Scope` job of `tests.yml`; `actionlint` passes

## 4. Documentation

- [x] 4.1 Update `docs/process/release.md` and `.es.md`: step 10, the mentions of the action in "Windows package managers", its row in "Pinned actions" and how to update `komac`; `mkdocs build --strict` passes and no page mentions `winget-releaser`

## 5. Verification

- [x] 5.1 Change one digit of the checksum and put `winget-releaser` back, one at a time: the script and the check fail with a clear message; undo both
- [x] 5.2 `./gradlew test koverVerify detekt detektBaselineCheck` passes, launched with `taxilane build run`

## Workflow follow-up

- `code-review high` on the uncommitted change, fixing what holds up.
- Archive with `/openspec-archive-change`, then the implementation commit and push, the update with `develop` (SHA pins and docs of #464 if it is already there), the pull request to `develop` with `Closes #481`, and the issue to In review.
