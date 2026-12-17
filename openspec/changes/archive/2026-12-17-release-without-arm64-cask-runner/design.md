# Design

## Context

`release.yml` calls the reusable `smoke-test.yml`. For the caller, the result of a reusable workflow is the combined result of all its jobs, so one cancelled job makes `needs.smoke-test.result` non-successful. GitHub doesn't tell the caller why the job ended.
On top of that, a job's default `success()` condition looks at every job it depends on, directly or not. So if a job in the chain is accepted after a failure, the jobs after it are still skipped unless each one has its own condition.

When GitHub never acquires a runner for a job, the jobs API returns it with `conclusion: cancelled`, no `runner_name` and an empty `runner_group_name`. A job that started on a runner always has a `runner_name`, including one cancelled by `timeout-minutes` while it ran.

## Goals / Non-Goals

**Goals:**
- Tell "GitHub had no runner for the Apple Silicon Cask job" apart from every other smoke outcome, using data GitHub records for the run.
- Keep the decision in a script that a test checks with fixtures.

**Non-Goals:**
- Changing `smoke-test.yml`, its runners or its timeouts.
- Changing `Release candidate`, which gates nothing.
- Accepting a missing runner for any other job. The packaged app's smoke test on Apple Silicon stays required.

## Decisions

**A verdict job in `release.yml` reads the run's jobs.** `smoke-test-verdict` needs `smoke-test`, runs `if: ${{ !cancelled() }}` with `actions: read`, and outputs `passed`.
When `needs.smoke-test.result` is `success`, it passes without calling the API. Otherwise it fetches `GET /repos/{repo}/actions/runs/{run_id}/jobs?filter=latest` (paginated) into a file and runs `.github/smoke/smoke-verdict.sh <jobs.json>`.
`filter=latest` takes each job's latest attempt, so a rerun of the failed jobs is judged on its own attempt.
Alternative: give the arm64 Cask entry `continue-on-error`. Rejected because it also hides real failures of that job, and it doesn't reliably cover a job that never started.
Alternative: remove the arm64 Cask entry. Rejected because it loses the check of the Cask's arm64 URL and checksum on every release, not only when GitHub has no capacity.

**The script decides by job name, conclusion and runner.** It considers the jobs whose name starts with `Smoke test / `.
It passes when every one of them succeeded, or when the only ones that didn't are named `Smoke test / Homebrew Cask on macOS Apple Silicon`, ended `cancelled` and have no `runner_name`. In the second case it prints a `::warning::` saying the Cask wasn't smoke tested on Apple Silicon because GitHub gave the job no runner.
Any other case fails, naming each job that blocks the release and its conclusion. An empty list of smoke jobs also fails, so an API change can't pass a release by accident.
The job name is the one GitHub shows (`<caller job name> / <job name>`), so renaming either job means updating the script and its fixtures. The test fixtures use that same name.

**The jobs after the verdict check their needs explicitly.** `create-release` needs `[resolve-version, smoke-test-verdict]` with `if: ${{ !cancelled() && needs.resolve-version.result == 'success' && needs.smoke-test-verdict.outputs.passed == 'true' }}`.
`attest-assets`, `publish-release` and the three `update-*` jobs get `!cancelled()` plus `result == 'success'` on each job they need. A cancelled run still stops everything.

**The test runs in CI with fixtures.** `.github/smoke/smoke-verdict-test.sh` runs the script on JSON fixtures in `.github/smoke/fixtures/verdict/`, trimmed copies of the jobs API response. It checks the exit status and the warning for these cases: all jobs passed; only the arm64 Cask job cancelled without a runner; arm64 Cask cancelled with a runner; arm64 Cask failed; another job cancelled without a runner; arm64 Cask without a runner plus another job failed; no smoke jobs. The `Static analysis` job of `test-suite.yml` runs it, since that job already runs on Linux with `jq`.

## Risks / Trade-offs

- [A Cask regression that only shows on arm64 ships when there's no arm64 runner] → The Intel Cask job and the arm64 app smoke test still run, and the warning appears on the release run, so the Cask can be checked by hand.
- [GitHub changes how it reports a job that never got a runner] → The script only accepts the exact combination of conditions. Anything else blocks the release, so a change makes the release stricter, not looser.
- [The jobs after the verdict now carry their own conditions, which future jobs must copy] → `docs/process/release.md` says so next to the job list.

## Migration Plan

1. Merge this fix into `release/1.4.0` through its pull request.
2. Open a new `release/1.4.0` → `main` pull request and merge it. Its merge starts a new `Release` run with the new workflow, which tags the merge commit (`v1.4.0` doesn't exist yet).
3. Back-merge `release/1.4.0` into `develop` as the branching model says.

Rollback: revert the commit on the release branch. The workflow goes back to requiring every smoke job.
