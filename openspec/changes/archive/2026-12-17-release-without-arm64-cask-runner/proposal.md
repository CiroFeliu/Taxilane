# Proposal

## Why

The 1.4.0 release couldn't be published. GitHub never gave a runner to the Homebrew Cask smoke test on macOS Apple Silicon, in three attempts in a row ("The job was not acquired by Runner of type hosted even after multiple attempts", with a notice about macOS arm64 capacity).
Every other smoke test passed, including the packaged app's smoke test on Apple Silicon. Today a shortage of hosted runners at GitHub blocks a release just as a real failure would.

## What Changes

- The release workflow judges the smoke test with a verdict. The smoke test passes when every job passed. It also passes when the only job that didn't pass is the Homebrew Cask job on Apple Silicon, and that job was cancelled without ever getting a runner. In that case the run shows a warning saying the Cask wasn't smoke tested on Apple Silicon.
- Any other outcome still blocks the release: a job that failed, a job cancelled after it started on a runner, or any other job left without a runner.
- The jobs after the verdict (tag and draft release, attestations, publishing, the three package manifests) depend on the verdict and on each other's results, so a smoke job accepted as "no runner" doesn't skip them.
- The release process docs say when a missing runner is accepted and what the warning means.
- The `Release candidate` workflow doesn't change: it gates nothing, and its red smoke job keeps showing the missing runner.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `continuous-integration`: a new requirement: a Homebrew Cask smoke test on Apple Silicon that GitHub never ran doesn't block a release, and shows a warning; every other smoke outcome keeps blocking.

## Impact

- `.github/workflows/release.yml`: a new verdict job and new conditions on the jobs after it.
- A new verdict script in `.github/smoke/`, with a fixture test run by the `Static analysis` job of `.github/workflows/test-suite.yml`.
- `docs/process/release.md` and `docs/process/release.es.md`.
- To ship 1.4.0, this fix lands on `release/1.4.0` and that branch goes to `main` again through a new release pull request. A rerun of the failed run would use the old workflow.
