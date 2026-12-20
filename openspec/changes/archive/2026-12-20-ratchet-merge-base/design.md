# Design

## Context

See proposal.md for the motivation. What shapes the approach:

- On a `pull_request` event, `actions/checkout` checks out GitHub's merge of the pull request into its base, frozen when the event fired. In the failing run `HEAD` was "Merge a4a002b5 into 3100d95c", while `git fetch --depth=1 origin develop` brought a later tip. So CI already checks the combination with the base as it was when the run was triggered; only the reference it compares with was wrong.
- The same job runs locally against `origin/develop`, where `HEAD` is the branch itself and may be behind its base.
- The checkout is shallow (depth 1) and so is the fetch, so no merge-base can be computed there: `git merge-base` exits with 1.
- The head side is read from the working tree, so uncommitted changes are checked too. That doesn't change.

## Goals / Non-Goals

**Goals:**
- Report only what the change itself loosens, in CI and locally.
- Never pass when the reference is unknown or unreliable.

**Non-Goals:**
- Detecting, before the merge, pull requests that are only wrong in combination. Today's check doesn't guarantee it either (see Risks).
- Changing what counts as loosening (`Ratchet.kt`'s rules) or the name and meaning of `RATCHET_BASE_REF`, which stays the base branch.

## Decisions

**The test computes the merge-base, not the workflow.** `RatchetTest` resolves `git merge-base --all <ref> HEAD` through a new helper, `RatchetBase` (in the architecture tests' package), and reads the base files at the resulting commit. CI and local runs then share one behaviour. Computing it in the workflow's shell and passing a commit would leave the local command in `AGENTS.md` with the old bug, and couldn't be unit tested.

**The job checks out the full history (`fetch-depth: 0`).** That brings every branch, so the separate `git fetch` is removed. The repository's pack is about 19 MB, and only this job pays for it. Discarded:
- `fetch-depth: 2` and `HEAD^1`: cheaper and exact today, but it relies on the checkout being GitHub's merge commit. If that ever changed, `HEAD^1` would be the branch's previous commit and the check would pass without comparing anything useful.
- Deepening the fetch until a merge-base appears: more logic, and a shallow history can yield an older common commit than the real one.

**A shallow clone is an error.** Because a truncated history can give an older, looser merge-base, the helper first checks `git rev-parse --is-shallow-repository` and fails. It's also the barrier for the workflow: if someone removes `fetch-depth: 0`, the ratchet fails instead of weakening silently.

**Every failure to resolve is an exception with the reason.** Exit code 1 (no common commit), any other code (unknown ref) and a shallow clone each get their own message, with the base's name. There is no fallback to the base's tip.

**With several merge-bases, compare with each.** They appear when a step of an epic merges `develop` and the epic merges it too. Git's single answer is arbitrary and could be the looser one. Values only tighten, so a correct change is no looser than any of them, and the findings are joined without duplicates.

**A merge not committed yet counts as merged.** The head side is the working tree, which during a merge already holds the other side, while `HEAD` doesn't. The merge-bases with `MERGE_HEAD`, when there is one, are added to those of `HEAD`, so a conflict resolved with the old value is reported before committing it too. Found by the code review.

**Results are still never reused.** `core/build.gradle.kts` doesn't change: with `RATCHET_BASE_REF` set the test task is never up to date nor cached. It's still needed, since a merge can move the merge-base without changing any input file.

**The regression tests use real Git repositories in temporary folders**, isolated from the user's Git configuration like the existing real-Git tests. The case that failed is written first and seen failing against the current behaviour. A fake would only repeat our assumptions about `git merge-base`.

## Risks / Trade-offs

- [Two pull requests are each fine against their merge-base, but not together] → The merge can't loosen a value silently: if only one side changed it, Git takes that side, and if both changed it differently there's a conflict, whose resolution is checked because the merge-base is then the merged commit. What can happen is that the code no longer matches the tightened value, and other checks catch that without the ratchet, on the next run of the pull request and always on the push to `develop`:
  - Length caps: `FileLength` fails when a file is over its cap.
  - Exception counts: `UseCaseDefaults` and `LegacyFileManagerFake` require the exact count.
  - Baselines: detekt fails on a finding whose entry was removed, and `detektBaselineCheck` on an entry no finding matches.

  The remaining cost is that it can turn `develop` red after the merge. That is already so today, since a green pull request isn't re-run when its base moves.
- [A branch far behind its base sees no warning locally that a cap went down] → Intended. Merging the base, which the process asks for before opening the pull request, brings the new value.
- [The full checkout is slower] → A few seconds on about 19 MB, in one job.

## Migration Plan

No data or released behaviour is affected. Open pull requests get the new check once their merge commit includes it. Rollback is reverting the commit.
