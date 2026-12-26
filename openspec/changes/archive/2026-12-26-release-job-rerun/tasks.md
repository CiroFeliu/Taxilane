# Tasks

## 1. Tag

- [x] 1.1 Move the "Tag merge commit" step as it is to `.github/release/tag-release-commit.sh`, write `.github/tests/tag-release-commit-test.sh` with a temporary Git repository and a fake `gh`, covering every tag scenario of the spec, and verify the "run again" case fails, reproducing the bug
- [x] 1.2 Make the script accept a tag on the release commit and fail on any other commit or unreadable remote, and verify the test passes

## 2. Draft release

- [x] 2.1 Move the "Create draft release" step as it is to `.github/release/create-draft-release.sh`, write `.github/tests/create-draft-release-test.sh` with a fake `gh`, covering every draft scenario of the spec and the notes in both languages, only in English and missing, and verify the notes cases pass and the existing draft case fails
- [x] 2.2 Make the script keep a single draft and fail on a published release, several releases or an unreadable list, and verify the test passes

## 3. Workflows and documentation

- [x] 3.1 Call both scripts from `create-release` in `.github/workflows/release.yml`, passing the version, commit and title as environment data, and verify the YAML parses and the job keeps its permissions and conditions
- [x] 3.2 Run both tests in the `Scope` job of `.github/workflows/tests.yml`, and verify every command of that step passes locally
- [x] 3.3 Add a section on continuing a failed release to `docs/process/release.md` and `docs/process/release.es.md`, away from the lines pull request #511 changes, and verify `mkdocs build --strict` passes

## 4. Integration

- [x] 4.1 Verify `.github/tests/workflow-supply-chain.sh`, `.github/tests/action-publishers.sh .`, `./gradlew test koverVerify` and `openspec validate release-job-rerun --strict` pass

## Workflow follow-up

- Review the uncommitted change with `code-review high`, archive it, commit, push, bring the branch up to date with `develop` and open the pull request against `develop` with `Closes #520`.
