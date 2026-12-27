# Tasks

Heavy builds and tests run through `taxilane build run -- <command>`. No task changes the real settings of Claude Code or Herdr: tests use fakes and sample inputs.

## 1. What the hook records

- [x] 1.1 In `HookCommandsTest`, add the regression tests of a `Stop` with a running subagent (recorded in background, nothing scheduled) and of an `agent_completed` while working (record untouched), and see them fail
- [x] 1.2 Add `backgroundAgents` to `AgentSessionRecord` and to `FileAgentSessionStore`; `FileAgentSessionStoreTest` covers writing and reading it, and a file without the field
- [x] 1.3 Move `agentStateOf` to a new file in `cli` with the notification table of the design and the reading of running subagents, and use it from the hook and from `HerdrStateHook`; the tests of 1.1 and `HerdrStateHookTest` pass
- [x] 1.4 Test every notification type of the table, an unknown one and a missing one, and an `idle_prompt` after a wait (recorded as done without the mark)
- [x] 1.5 Lower the cap of `TaxilaneCli.kt` if the file ends more than 10 lines under it; the architecture tests pass
- [x] 1.6 Update the `hook agent-state` rows of `docs/guide/cli.md` and `docs/architecture/cli.md` and the record's fields in `docs/architecture/domain.md`, with their Spanish pages; `mkdocs build --strict` passes

## 2. When a finished session works again

- [x] 2.1 Add the regression test of a done session whose transcript gets an away summary, in the detection and in `ReadAgentActivityUseCase`, and see it read as working
- [x] 2.2 Give `AgentSessionStore` the two times of a transcript; `FileAgentSessionStoreTest` covers an away summary, a prompt, an answer, a meta entry, a subagent's entries, a broken last line, a transcript longer than what is read, one without conversation and a missing one
- [x] 2.3 Move the state a record has now to one function over the store, used by `DetectRunningAgentsUseCase` and `ReadAgentActivityUseCase`, and lower their entries in `ArchitectureExceptions.kt`; the tests of 2.1 and the architecture tests pass
- [x] 2.4 Update `docs/agents.md` and `docs/architecture/domain.md`, with their Spanish pages; `mkdocs build --strict` passes

## 3. The app and `taxilane status`

- [x] 3.1 Add the regression test of a session waiting for a subagent outside any runner, and see it read as done; add the cases of Herdr working, idle and blocked, Orca done and working, the Herdr app done, a row paired by guess, two runners at once, the time it counts from, a record without its process, a transcript written during the wait, and a wait with a background shell too
- [x] 3.2 Carry the mark in `DetectedAgent` and apply the design's rule after merging the runners, in a file of its own; the tests of 3.1 and `DetectBackgroundAgentsTest` pass
- [x] 3.3 Test in `cli` that `status --json` gives `state` `background` with an empty `background` list for that session
- [x] 3.4 Say in the tooltip that Claude Code waits for a background subagent when there are no background shells, in English and Spanish; `AgentIndicatorModelTest` covers both texts
- [x] 3.5 Update `docs/agents.md`, the `background` field in `docs/guide/cli.md` and the detection in `docs/architecture/domain.md`, with their Spanish pages; `mkdocs build --strict` passes

## 4. Notifications with the app closed

- [x] 4.1 Add the tests of `PendingAgentNotifications` and `ReadAgentActivityUseCase`: a session waiting for a subagent stays silent, also with a notification already scheduled and a transcript written later; it notifies once after the turn that follows and after an `idle_prompt`; and `invoke`, which the leases read, still gives done
- [x] 4.2 Make `ReadAgentActivityUseCase.stateOf` return in background for a marked record; the tests of 4.1 pass
- [x] 4.3 Update `docs/architecture/notifications.md` and its Spanish page; `mkdocs build --strict` passes

## 5. Verification

- [x] 5.1 `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass
- [x] 5.2 With the built `taxilane` and a scratch repository, feed `hook agent-state` a sample `Stop` with a subagent and an `agent_completed`, with no Herdr variables in the environment, and check the recorded files

## Workflow follow-up

- `code-review high` on the uncommitted change, fixing what holds up.
- Archive the change and, in `docs/roadmap.md` and `docs/roadmap.es.md`, remove the two bullets it completes and add one for the other background tasks Claude Code lists (workflows, teammates, monitors) that still read as done.
- Implementation commit and push, update with `develop`, and the pull request to `develop`.
