# Design

## Context

`AgentDetection` already carries `scanFailure`. `remove`, `clean` and the `xcode` cleanup read it. `RepositoryStatusReader.read` and `readAll` keep only its `agents`, and `GroupStatusCommand` never reads the one in `MultirepoState`.

`DetectRunningAgentsUseCase` lists the processes with `ps -A`, keeps the agents and asks `lsof` for their folders. `lsof` ends with `1` when it couldn't report some process, which is normal when one ended in between. The code accepts any `1`, also an empty answer.

## Goals / Non-Goals

**Goals:**

- A script can tell "no agents" from "couldn't check" in every form of `status`.
- An `lsof` that reports nothing about processes that are still there is a failed scan.

**Non-Goals:**

- Changing the exit code of `status` or anything the watch prints.
- An `lsof` answer that misses only some of the live processes. It still counts as good, as today.
- Showing anything new in the desktop app, which already handles a failed scan.

## Decisions

**`agentsProblem` at the top of the document, only when there is one.** The scan is one for the whole document, so it doesn't belong to a worktree. The name and the "only when it fails" rule follow `statusProblem`. `agents` stays an array with what the runners report. Discarded: `agents: null`, which changes the type of a published field.

**One note per run on standard error, in text and in JSON.** `taxilane: couldn't check for running agents, so the ones shown may not be all: <reason>`. With `--all` the scan is shared by every project, so repeating it would say the same thing. Discarded: a non-zero exit code, since the rest of the status is valid and scripts that check the code would lose it.

**The watch builds its documents without the field.** Its spec says a failed scan prints no line, and a field that comes and goes would print two. `assemble`, which the watch shares, leaves the problem empty; only `read` and `readAll` fill it. `groupStatusJson` takes it as a parameter the watch doesn't pass.

**When `lsof` ends with `1` and reports none of the processes, they are listed again.** If one with the same number and name is still there, the scan fails with `ProcessListingFailed`; otherwise it's a good scan without agents. If the second listing fails or times out, that is the failure. It only runs in this case, so a normal scan costs the same. Discarded: `ps -p <pids>`, which also ends with an error when none of the processes exists, so it can't be told apart from a real failure.

**The second listing is `ps -x`, only the user's own processes.** This narrows the issue, which says "unless those processes have ended". `lsof` gives the same empty answer with `1` for another user's process as for one that ended. With `ps -A`, a `claude` run by another user of the machine would make every scan fail for good: `status` would always warn and the desktop app would show no agent. Checked on macOS and Linux: `ps -x` lists the user's processes, with or without a terminal, and leaves out the rest.

## Risks / Trade-offs

- [An agent of another user is still not reported] → As today. Its folder can't be read without permissions.
- [`remove` and `clean` now warn in the empty `lsof` case, and refuse if the second listing times out] → It's what they already do with any other failed scan.
- [On Windows the scan always fails, since there is no `ps` or `lsof`, so every `status` there has the note and `agentsProblem`] → It's true on every run: only what the runners report is known. `clean` and `remove` already warn on each run there. Leaving it out on Windows would bring back the bug this change fixes; the guide says it. Reading the processes on Windows is a separate change.
- [A script that treats any standard error output as a failure will notice the note] → Only when agents couldn't be checked, which is what it needs to know.
