## Context

Each watched repository keeps its last Git read, with the fingerprint of Git's metadata and the time it was read. A check reuses it while the fingerprint is the same and less than a minute has passed, whether the read worked or not. A read can also fail in part: a worktree's status, the main branch and the recorded bases are read apart, and their failures become an empty value.

`status` resolves the multirepo of the directory before anything else, but skips it with `--watch`. The groups are read by `ReadGroupsUseCase`, which reads Git and the agents in one go and keeps nothing.

`git worktree list` answers for the repository it finds going up from the folder, and nothing compares the answer with the folder it was asked about.

## Goals / Non-Goals

**Goals:**
- One rule for reusing a read, shared by the watch of repositories and of a multirepo.
- `status`, `--all` and `--watch` print the same document for the same place.

**Non-Goals:**
- Hiding a failed read: the line with the error is still printed, and corrected by the next check.
- Keeping `status --watch` without `--all` alive when its only repository can't be read: it still ends with exit code 1.
- Reading only the repository that changed in a multirepo.
- The other clocks of `core`, whose times are compared with file dates or saved to disk.

## Decisions

**A read says whether it is complete.** `GitRead` and `GroupsGit` carry `isComplete`, false when anything Git was asked for failed, and only a complete read is reused. A base that can't be resolved counts too, and no longer fails the whole read, which ended a watch without `--all`. Git answers 1 for a ref that doesn't exist, so any other exit code while looking for the main branch or a base is a failure, not a missing branch. Discarded: checking only that the listing worked, as the issue proposes, which would leave a worktree without its status, or the wrong base, for a minute.

**The recorded bases are read once.** `readGit` read them twice, once for their names and once inside `resolveRecordedBases`, which hid the failure of its own read. It now resolves the ones already read, which also saves a Git process per repository.

**Elapsed time uses `TimeSource`.** The watch takes a `TimeSource` and keeps a `TimeMark`, so a system clock can't be passed to it. Discarded: treating a negative age as old, which leaves a clock set forward and back unsolved.

**The watch prints a multirepo's groups.** It is what the spec and the help already promised, and the maintainer chose it over rejecting the folder with exit code 2. `ReadGroupsUseCase` is split into `readGit`, which can be reused, and `withAgents`, which runs on every check and takes the last detection, so a failed process scan keeps the known agents here too. `invoke` is both, so `status` and `clean` don't change.

**The multirepo is validated only when its groups are read.** The watch now looks for the multirepo in every directory, and validating it there would stop the watch of a healthy repository because a sibling is missing. `ResolveMultirepoUseCase.locate` finds it without validating, and `status` validates once it knows it is in the multirepo folder. A repository that can't be read because Git ran out of time is an error there, since taking it as "no repository" would show the groups for the whole watch.

**A multirepo is read again as a whole.** Its fingerprint is the ones of its repositories together, and one that can't be watched makes every check read again. Discarded: a read per repository, since groups are built from all the listings.

**The folder is checked where worktrees are listed.** `ListWorktreesUseCase` runs `git rev-parse --show-prefix` only when no listed path is the project's folder, and fails when Git places the folder below the top of a checkout. Only a submodule costs one more Git process, since Git lists it by its Git folder. Discarded: failing whenever no worktree matches, which would break repositories whose Git folder is elsewhere; looking for `.git` in the folder, which breaks the same ones; and checking it only in `status --all`, since the desktop app and the groups listed the outer repository too.

**Group status leaves `TaxilaneCli.kt`.** It goes to `GroupStatusCommand.kt` and `GroupsWatchCommand.kt`, and the file's cap goes down with it. The unused parameter `withUngrouped` is removed.

**Barriers.**
- #475: a contract test runs `--json`, `--all` and `--watch` over a repository, a multirepo folder that isn't one and one that is, and compares their documents.
- #458: the parameter's type, and an architecture rule against `currentTimeMillis` in `cli`. The regression test that sets the clock back was seen failing before the fix, and can't be written against a `TimeSource`, which doesn't go back.
- #456: the Git contract battery checks the listing and `--show-prefix` against real Git and the fake.
- #474: regression tests for each part of a read that can fail. No rule can tell a failure hidden on purpose from one hidden by mistake.

## Risks / Trade-offs

- [A comparison with the upstream or the base that fails with an exit code still reads as "no comparison"] → Git answers 128 both when the upstream doesn't exist and when it fails, so they can't be told apart without reading its messages. A comparison that runs out of time is a failure and is read again.
- [A worktree whose status always fails makes its repository be read on every check] → It costs what a repository without readable metadata already costs, and only until the worktree is repaired.
- [Reading a multirepo is sequential, so one with many worktrees takes longer than a check] → Checks don't overlap: the next one waits for the interval after the previous ends.
- [A multirepo's declaration edited during the watch isn't noticed] → The same as projects registered while `--all` is watching; the guide says it.
- [The monotonic clock may stop while the machine sleeps] → After waking up, an unstaged edit shows within a minute of watching.
