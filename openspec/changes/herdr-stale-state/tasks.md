# Tasks

## 1. Permission prompts

- [ ] 1.1 In `HerdrAgentStateReporterTest`, add the regression test of a permission prompt never seen blocked, and see it fail; add the cases of a late blocked, a failed read between checks and a notification of another type that keeps the label
- [ ] 1.2 Make the watch after `needs you` end on two consecutive working checks for a permission prompt; the tests of 1.1 and the existing ones pass
- [ ] 1.3 Pass `--permission-prompt` from the hook's `notification_type` to `hook herdr-state` and parse it; `HookCommandsTest` and `ParseArgumentsTest` cover it with and without the flag

## 2. Background subagents

- [ ] 2.1 In `HerdrAgentStateReporterTest`, add the regression test of a turn that ends with a subagent and no shell, and see it fail; add the cases of a shell that ends first, a subagent stopped without a new turn and a single not-working check
- [ ] 2.2 Report `in background` for a running subagent and end it with the rule of the design; the tests of 2.1 pass
- [ ] 2.3 Pass `--background-agents` from the `Stop` input's `background_tasks` and parse it; tests cover a running subagent, a finished one, a shell only, and a missing or malformed list

## 3. Documentation

- [ ] 3.1 Update the sidebar section of `docs/agents.md` and `docs/agents.es.md`; `mkdocs build --strict` passes

## 4. Verification

- [ ] 4.1 `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass

## Workflow follow-up

- `code-review high` on the uncommitted change, fixing what holds up.
- Archive the change and add to the roadmap the follow-ups left out: background subagents in the desktop app, `taxilane status` and notifications, and the notification types that don't wait for the user.
- Implementation commit and push, update with `develop`, and the pull request to `develop`.
