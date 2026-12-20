# Tasks

## 1. Compare with the merge-base

- [x] 1.1 Extract the reading of the base from `RatchetTest` into `RatchetBase`, keeping today's behaviour (the base's tip), and verify `RatchetTest` still passes with `RATCHET_BASE_REF=origin/develop`
- [x] 1.2 Add `RatchetBaseTest` on real temporary Git repositories with the regression case (the base lowers a cap after the branch started) and verify it fails with "raised from 97 to 99" before the fix
- [x] 1.3 Read the base at `git merge-base --all <ref> HEAD`, joining the findings of every merge-base, and verify the regression test passes
- [x] 1.4 Cover the cases that must still fail: a cap raised by the branch, a conflict resolved by keeping the old cap after merging the base (with the merge committed and not yet committed), and a cap looser than only one of two merge-bases; verify the tests pass
- [x] 1.5 Cover a baseline entry removed in the base afterwards, which isn't reported, and one added by the branch, which is; verify the tests pass
- [x] 1.6 Fail with the base's name and the reason for an unknown ref, unrelated histories and a shallow clone, and verify with one test for each
- [x] 1.7 Update the ratchet instruction in `AGENTS.md`, and what the check compares with in `docs/architecture/overview.md` and `overview.es.md`; verify no text still says it compares with the base branch's current values

## 2. Continuous integration

- [x] 2.1 Set `fetch-depth: 0` in the `static-analysis` job's checkout and remove the shallow `git fetch`; verify in a local full clone of a merge commit, with the base moved ahead, that the step's command passes, and that it fails in a shallow one
- [x] 2.2 Update the description of the `Static analysis` job in `docs/process/release.md` and `release.es.md`, and verify both say the same

## 3. Integration checks

- [x] 3.1 Verify `./gradlew test koverVerify` and `./gradlew detekt detektBaselineCheck` pass
- [x] 3.2 Verify the ratchet passes on this branch with `RATCHET_BASE_REF=origin/develop`, and that a second run with no changes executes the test again

## Workflow follow-up

- Run the code review on the uncommitted change, archive this change, check the roadmap, and bring the branch up to date with `develop`.
- Open the pull request to `develop` and check in its `Static analysis` log that the ratchet ran with the full history.
