## 1. Prerequisite

- [x] 1.1 Start from #433's pushed branch (`feature/status-path`), merged into this one, and once #433 is in `develop` merge `origin/develop` instead; check that `StatusCommand.kt` reads a repository from a resolved `ProjectConfig`; verify `./gradlew :cli:test` passes after the merge.

## 2. Parse the options

- [x] 2.1 Add `all`, `watch` and `interval` to `CliCommand.Status` and accept `--all`, `--watch` and `--interval <seconds>` in `parseStatus`: `--all` with a path, `--watch` without `--json`, `--interval` without `--watch`, and an interval that isn't a whole number of at least 1 fail with exit code 2; verify with parser tests in `cli`.

## 3. Read every project

- [x] 3.1 Split the read from #433 (if it doesn't already) so the machine-wide reads (desktop turn, build turn, physical devices, Herdr and Herdr app roots, Orca's origins and ports) are read once and passed to each repository's read, with a worktree-read semaphore that can be shared; verify the existing `status` tests pass unchanged.
- [x] 3.2 Add `StatusAllCommand.kt`: list the catalog, read each project concurrently with its registered `ProjectConfig` under one shared `MAX_CONCURRENT_STATUS_READS` semaphore, keep the catalog's order, and turn a missing folder or non-repository into a per-project error; dispatch to it from `TaxilaneCli` with one line; verify with CLI tests for the spec's scenarios (two projects, empty catalog, deleted repository, not a repository, unreadable catalog, run outside a repository) and one that the machine-wide reads run once for several projects.
- [x] 3.3 Print the text output (project line, its worktree lines through `status`'s line function, a blank line between projects, `error: <reason>` for a broken one) and the JSON (`projects` with `name`, `id`, `error` and `statusJson`'s fields); verify with tests that each element's `repository`, `mainBranch` and `worktrees` equal `status --json` for that repository and that a broken element has every field.
- [x] 3.4 Add an end-to-end test in `cli/src/e2eTest` that registers two temporary repositories in a temporary catalog, runs `status --all --json` once from a non-repository directory and compares each element with `status --json` run inside each; verify with `./gradlew :cli:e2eTest`.

## 4. Watch

- [x] 4.1 Add `StatusWatchCommand.kt`: a loop over checks with an injected clock and delay; each check reads every repository's Git metadata fingerprint, detects agents and reads the machine-wide state once, re-reads a repository's worktrees and statuses only when its fingerprint changed or a minute passed, and reuses the last statuses otherwise; dispatch to it from `TaxilaneCli` with one line; verify with tests that drive several checks with fakes: an unchanged fingerprint doesn't re-read statuses, a changed one does, the minute-long full read happens, agents are re-read every check.
- [x] 4.2 Print one flushed compact JSON line per repository only when its document differs from the last printed (the `status --json` document, or the `--all` element), report a repository that can't be read as an `error` line with `--all` and as exit code 1 without it, and end with exit code 0 when cancelled or when writing fails because the pipe closed; verify with tests for the spec's scenarios (first lines, commit in one repository, nothing changed, agent starts, one repository, unstaged edit within a minute, repository deleted, client goes away).
- [x] 4.3 Add an end-to-end test in `cli/src/e2eTest` that starts `status --watch --json --interval 1` on a temporary repository, reads its first line, makes a commit, reads the next line with the new status, then closes the pipe and checks the exit code is 0; verify with `./gradlew :cli:e2eTest`.
- [x] 4.4 Lower `TaxilaneCli.kt`'s cap if it shrinks more than 10 lines under it, and keep the new files under the general cap; verify with `./gradlew :core:test --tests 'dev.taxilane.architecture.*'`.

## 5. Document

- [x] 5.1 Document `--all`, `--watch` and `--interval` in `taxilane help status` (`CliHelp.kt`) and in `docs/guide/cli.md` and `docs/guide/cli.es.md`: the synopsis, the text output, a `status --all --json` section with an example and the `name`, `id` and `error` fields, and a `status --watch --json` section with what each line is, what is re-read and how often (including the minute-long delay for unstaged edits) and how it ends; verify the help test and `mkdocs build --strict`.

## 6. Validate

- [x] 6.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`; all pass.
- [x] 6.2 Run the built CLI by hand from `/tmp`: `taxilane status --all --json` lists every registered project and each element matches `status --json` run inside it; compare its CPU time (`/usr/bin/time`) with one `status --json` per project; leave `status --all --watch --json` running for a few minutes, make a commit and an agent start, check the lines that appear, and note its CPU and memory while idle for the docs.

## Workflow follow-up

- `code-review high` on the uncommitted change, fix what holds up, re-run the tests.
- Archive the change (the roadmap only if it mentions this), then commit and push.
- Update with `develop` after #433 is merged, then open the pull request against `develop` with `Closes #432`, assigned to CiroFeliu, and move #432 to In review.
