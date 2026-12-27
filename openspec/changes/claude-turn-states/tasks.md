# Tasks

Heavy builds and tests run through `taxilane build run -- <command>`. No task changes the real settings of Claude Code or Herdr: tests use fakes and sample inputs.

## 1. What the hook records

- [ ] 1.1 In `HookCommandsTest`, add the regression tests of a `Stop` with a running subagent (recorded in background, nothing scheduled) and of an `agent_completed` while working (record untouched), and see them fail
- [ ] 1.2 Add `backgroundAgents` to `AgentSessionRecord` and to `FileAgentSessionStore`; `FileAgentSessionStoreTest` covers writing and reading it, and a file without the field
- [ ] 1.3 Move `agentStateOf` to a new file in `cli` with the notification table of the design and the reading of running subagents, and use it from the hook and from `HerdrStateHook`; the tests of 1.1 and `HerdrStateHookTest` pass
- [ ] 1.4 Test every notification type of the table, an unknown one and a missing one, and an `idle_prompt` after a wait (recorded as done without the mark)
- [ ] 1.5 Lower the cap of `TaxilaneCli.kt` if the file ends more than 10 lines under it; the architecture tests pass
- [ ] 1.6 Update the `hook agent-state` rows of `docs/guide/cli.md` and `docs/architecture/cli.md` and the record's fields in `docs/architecture/domain.md`, with their Spanish pages; `mkdocs build --strict` passes

## 2. The app and `taxilane status`

- [ ] 2.1 Add the regression test of a session waiting for a subagent outside any runner, and see it read as done; add the cases of Herdr working, idle and blocked, Orca done and working, the Herdr app done, a row paired by guess, a record without its process, a transcript written during the wait, and a wait with a background shell too
- [ ] 2.2 Carry the mark in `DetectedAgent` and apply the design's rule after merging the runners, in a file of its own; the tests of 2.1 and `DetectBackgroundAgentsTest` pass
- [ ] 2.3 Test in `cli` that `status --json` gives `state` `background` with an empty `background` list for that session
- [ ] 2.4 Say in the tooltip that Claude Code waits for a background subagent when there are no background shells, in English and Spanish; `AgentIndicatorModelTest` covers both texts
- [ ] 2.5 Update `docs/agents.md`, the `background` field in `docs/guide/cli.md` and the detection in `docs/architecture/domain.md`, with their Spanish pages; `mkdocs build --strict` passes

## 3. Notifications with the app closed

- [ ] 3.1 Add the tests of `PendingAgentNotifications` and `ReadAgentActivityUseCase`: a session waiting for a subagent stays silent, also with a notification already scheduled and a transcript written later; it notifies once after the turn that follows and after an `idle_prompt`; and `invoke`, which the leases read, still gives done
- [ ] 3.2 Make `ReadAgentActivityUseCase.stateOf` return in background for a marked record; the tests of 3.1 pass
- [ ] 3.3 Update `docs/architecture/notifications.md` and its Spanish page; `mkdocs build --strict` passes

## 4. Verification

- [ ] 4.1 `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass
- [ ] 4.2 With the built `taxilane` and a scratch repository, feed `hook agent-state` a sample `Stop` with a subagent and an `agent_completed`, with no Herdr variables in the environment, and check the recorded files

## Workflow follow-up

- `code-review high` on the uncommitted change, fixing what holds up.
- Archive the change and, in `docs/roadmap.md` and `docs/roadmap.es.md`, remove the two bullets it completes and add one for the other background tasks Claude Code lists (workflows, teammates, monitors) that still read as done.
- Implementation commit and push, update with `develop`, and the pull request to `develop`.
