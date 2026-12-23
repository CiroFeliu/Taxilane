# Design

## Context

See `proposal.md` for the motivation. What shapes the approach:

- `winget-releaser` is already pinned; everything else is used by major tag.
- The `Scope` job of `tests.yml` runs on every pull request, documentation-only ones included, and already runs the scripts of `.github/tests/`. `Tests verdict`, which `develop` requires, fails when `Scope` fails.
- Issue #463 (pull request #468) changes `test-suite.yml` and `smoke-test.yml`, and issue #467 changes `docs.yml`.

## Goals / Non-Goals

**Goals:** no moving reference in a workflow, no download that can fall back to HTTP, and a barrier for both.

**Non-Goals:**

- Moving to a newer version of any action: each one is pinned to the commit its major tag points to today, so the same code keeps running.
- The actions another action uses inside. `winget-releaser` runs `cargo-bins/cargo-binstall@main`, which this repository can't pin.
- PowerShell downloads (`Invoke-RestMethod`): the only one, in `.github/smoke/`, belongs to #463.

## Decisions

### `actions/*` is pinned too

A tag of `actions/*` can move like any other, and these actions run in the jobs that hold the signing certificate and publish the release. GitHub's guidance exempts nobody, and one rule without exceptions is simpler to check and explain.

*Alternative: leave `actions/*` by tag.* GitHub already runs the runner, so the extra trust is small, and Dependabot would open fewer pull requests. Discarded because the group below removes most of that cost.

### A check of our own instead of `zizmor`

`.github/tests/workflow-supply-chain.sh <root>` reads the workflows and prints every violation, with a test next to it like the other scripts there.

*Alternative: `zizmor`.* Its `unpinned-uses` audit covers the first rule, but no audit covers `curl`, so our own check would be needed anyway. It has no list of audits to run, only a way to disable them one by one, so adopting it means triaging about forty audits: worth its own change. It would also be one more tool to download, pin and update.

*Alternative: GitHub's setting that requires pinned actions (`sha_pinning_required`).* It covers no downloads, lives outside the repository, and could break the winget job if it also applies to the unpinned action nested in it, which is not confirmed.

*Alternative: an architecture test in Kotlin.* It would run in every local `./gradlew test`, but those tests are about the code of the modules, and it wouldn't run on documentation-only pull requests.

### It runs in the `Scope` job

It takes no change in `test-suite.yml` or in the verdict script, and it fails in seconds. When it fails the test suite is skipped, so its result only comes after fixing the workflow.

### What the check accepts

- `uses:` with a path under `./.github/`, whose files are checked too, or `owner/repo[/path]@<40 hex digits> # v<version>`. The comment is required because Dependabot reads and updates it, and without it nobody can tell which version runs. Docker images are refused; none is used.
- For `curl`, lines joined by a backslash count as one command line, and each command of that line, split at `;`, `&&` and pipes, needs its own `--proto '=https'` outside comments and no other protocol, since `curl` applies the last one it is given. It is required without looking for `-L`, which hides in groups of options such as `-sSL`. A false positive is possible in a text that names `curl` or a quoted separator; it fails on the safe side.
- It reads the files as text. A YAML parser would be a dependency for a rule about single lines.
- The scripts in `.github/tests/` are left out of the `curl` rule because the check and its cases contain the commands it looks for.

### Pinned commits

Read from each official repository with `git ls-remote`; annotated tags are resolved to their commit. The version is the exact tag on the same commit as the major tag.

| Action | Version | Commit |
|---|---|---|
| `actions/checkout` | v7.0.1 | `3d3c42e5aac5ba805825da76410c181273ba90b1` |
| `actions/setup-java` | v6.3.0 | `d1374f8ac74474200d16ef8ecee22c7ae7a51880` |
| `actions/setup-python` | v7.1.0 | `6d4fd22b20465ccc0f7354476588e8df7c9ca0e0` |
| `actions/setup-node` | v7.2.0 | `8fccf151e3ba8038c300f83b40c8fd1e94f9c5ce` |
| `actions/upload-artifact` | v7.0.2 | `cf430e030ddbb5b0abf93d22962f4752f3646cd9` |
| `actions/download-artifact` | v8.0.2 | `9000827ccba6bdab643e8b6fd33ac0654aef8333` |
| `actions/attest` | v4.2.2 | `1e69f48acb82d1966a394da916b4c1698aa569d6` |
| `gradle/actions` | v6.5.0 | `e8fca55a592a1b6a1217db26eec54c8faaf5aceb` |
| `vedantmgoyal9/winget-releaser` | v2 | `b7370d4d152efdce803a26cc6ca9eee58cb2ad54` |

### One Dependabot group for the actions

By tag, only a new major version opened a pull request; by SHA, every patch does. One group turns them into one pull request a week.

### The table of pinned actions leaves the docs

`docs/process/release.md` repeats the commit of `winget-releaser`, which Dependabot doesn't update there. The section explains the rule and points to the workflows instead.

## Risks / Trade-offs

- [Dependabot raises no vulnerability alerts for actions pinned by SHA] → the weekly version updates still bring the fixes; review that pull request every week.
- [A pinned commit could be malicious in a later update] → the update is a pull request that shows the version and the commit, reviewed like any other.
- [Pull request #468 adds a `curl` without `--proto` to `test-suite.yml`] → whichever is merged second adds the option. If it is this one, it does so when merging `develop`.
- [Pull requests open today that touch a `uses:` line conflict] → the lines are independent and the check tells which one is left by tag.
- [The release workflow can't be tried without a release] → `actionlint`, the same `curl` commands run locally against the published files, and the release candidate of the next version.
