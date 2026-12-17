## 1. Prerequisite

- [ ] 1.1 Wait for #433 (`feature/status-path`) to be in `develop`, merge `origin/develop` into this branch and check that `StatusCommand.kt` reads a repository by directory; verify `./gradlew :cli:test` passes after the merge.

## 2. Parse `--all`

- [ ] 2.1 Add `all` to `CliCommand.Status` and accept `--all` in `parseStatus`; `--all` with a path fails with `'--all' can't be used with a path` and exit code 2; verify with parser tests in `cli`.

## 3. Read every project

- [ ] 3.1 Split the read from #433 so the machine-wide reads (desktop turn, build turn, physical devices, Herdr and Herdr app roots, Orca's origins and ports) are read once and passed to each repository's read, with a worktree-read semaphore that can be shared; verify the existing `status` tests pass unchanged.
- [ ] 3.2 Add `StatusAllCommand.kt`: list the catalog, read each project concurrently with its registered `ProjectConfig` under one shared `MAX_CONCURRENT_STATUS_READS` semaphore, keep the catalog's order, and turn a missing folder or non-repository into a per-project error; dispatch to it from `TaxilaneCli` with one line; verify with CLI tests for the spec's scenarios (two projects, empty catalog, deleted repository, not a repository, unreadable catalog, run outside a repository) and one that the machine-wide reads run once for several projects.
- [ ] 3.3 Print the text output (project line, its worktree lines through `status`'s line function, a blank line between projects, `error: <reason>` for a broken one) and the JSON (`projects` with `name`, `id`, `error` and `statusJson`'s fields); verify with tests that each element's `repository`, `mainBranch` and `worktrees` equal `status --json` for that repository and that a broken element has every field.
- [ ] 3.4 Add an end-to-end test in `cli/src/e2eTest` that registers two temporary repositories in a temporary catalog, runs `status --all --json` once from a non-repository directory and compares each element with `status --json` run inside each; verify with `./gradlew :cli:e2eTest`.
- [ ] 3.5 Lower `TaxilaneCli.kt`'s cap if it shrinks more than 10 lines under it, and keep the new file under the general cap; verify with `./gradlew :core:test --tests 'dev.taxilane.architecture.*'`.

## 4. Document

- [ ] 4.1 Document `--all` in `taxilane help status` (`CliHelp.kt`) and in `docs/guide/cli.md` and `docs/guide/cli.es.md`: the synopsis, the text output, and a `status --all --json` section with an example and the `name`, `id` and `error` fields; verify the help test and `mkdocs build --strict`.

## 5. Validate

- [ ] 5.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`; all pass.
- [ ] 5.2 Run the built CLI by hand from `/tmp`: `taxilane status --all --json` lists every registered project, each element matches `status --json` run inside it, and compare its CPU time (`/usr/bin/time`) with one `status --json` per project.

## Workflow follow-up

- `code-review high` on the uncommitted change, fix what holds up, re-run the tests.
- Archive the change, adding a `taxilane status --watch` bullet to the roadmap (both languages) with the measurement from 5.2, then commit and push.
- Update with `develop`, then open the pull request against `develop` with `Closes #432`, assigned to CiroFeliu, and move #432 to In review.
