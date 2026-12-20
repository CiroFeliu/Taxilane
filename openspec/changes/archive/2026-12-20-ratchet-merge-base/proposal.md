# Proposal

## Why

The ratchet compares a change with the tip of its base branch, so it blames the change for what others tightened there in the meantime. On 2026-12-20 a pull request that touched no cap failed with "raised from 97 to 99": its run checked out a merge with `develop` as it was at 11:46, and fetched `develop` at 11:53, after another pull request had lowered the cap. Any run still in progress, or re-run, when a cap, count or baseline is tightened fails the same way, and so does a local run on a branch that is behind its base.

## What Changes

- The ratchet compares caps, counts and baselines with the merge-base of the change and its base branch: the last state of the base the change includes.
- What the base tightens afterwards is not reported until the change merges it. From then on it counts, so resolving a conflict by keeping the old, looser value still fails.
- The check fails with a clear message when the merge-base can't be determined: unknown base, unrelated histories or a shallow clone.
- The `Static analysis` job checks out the full history, which the merge-base needs.
- `AGENTS.md` and the documentation (English and Spanish) say what the ratchet compares with.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `architecture-rules`: length caps and exception counts are compared with the merge-base; a merge-base that can't be determined fails the check; the reason results are never reused changes.
- `static-analysis`: baselines are compared with the merge-base.
- `continuous-integration`: the pull request's ratchet isn't affected by what reaches the base branch after the run's checkout.

## Impact

- Tests: `RatchetTest.kt`, plus a new helper and its tests in `core/src/test/kotlin/dev/taxilane/architecture/`.
- CI: the `static-analysis` job of `.github/workflows/test-suite.yml`.
- Docs: `AGENTS.md`, `docs/architecture/overview.md`, `docs/process/release.md` and their Spanish translations.
- No production code and no user-facing behaviour.
