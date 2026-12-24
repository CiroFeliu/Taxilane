# Tasks

## 1. Check

- [x] 1.1 Add `.github/tests/workflow-supply-chain-test.sh` with the cases of the specs (tag, branch, short SHA, `actions/*` by tag, SHA without version, pinned, relative path, Docker image; `curl` with and without `-L`, in several lines, twice on one line, in a script) and see it fail
- [x] 1.2 Add `workflow-supply-chain.sh` until its test passes on macOS, `shellcheck` reports nothing on both, and running it on the repository lists today's unpinned actions and the three `curl` commands

## 2. Workflows

- [x] 2.1 Pin every external action to the commits of the design's table with the version comment, reading them again from the official repositories; the check reports no action
- [x] 2.2 Add `--proto '=https' --tlsv1.2` to the three `curl` commands; the check passes, and both downloads work locally with those options
- [x] 2.3 Run the check and its test in the `Scope` job of `tests.yml`; `actionlint` passes on every workflow
- [x] 2.4 Group the updates of `github-actions` in `.github/dependabot.yml`; the file parses as YAML and follows the form of the groups already there

## 3. Documentation

- [x] 3.1 Rewrite "Pinned actions" in `docs/process/release.md` and `.es.md` (every action, the version comment, the HTTPS rule, the check and how to get a SHA) and remove its table; `mkdocs build --strict` passes

## 4. Verification

- [x] 4.1 Put one action back by tag and remove one `--proto`, one at a time: the check fails naming the file and the line; undo both
- [x] 4.2 `./gradlew test koverVerify detekt detektBaselineCheck` passes, launched with `taxilane build run`

## Workflow follow-up

- `code-review high` on the uncommitted change, fixing what holds up.
- Archive with `/openspec-archive-change`, then the implementation commit and push, the update with `develop` (adding `--proto` to the `curl` of #468 if it is already there), the pull request to `develop` with `Closes #464`, and the issue to In review.
- On the pull request, the test of the script passes in the `Scope` job, which runs it with the Linux tools.
