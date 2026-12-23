# Tasks

## 1. Guide rule

- [ ] 1.1 Check `--serial`, `--udid`, `boot`, `shutdown`, `close --shutdown` and the default device selection again in agent-device's current documentation, without installing or running it, and record any difference in design.md. Verify: design.md names the version checked
- [ ] 1.2 Add `WorkflowCondition.AGENT_DEVICE`, the `agentDeviceInstalled` context field and the `resources.agent-device` rule, with its text per declared platform in `AgentDeviceRuleText.kt`. Verify: a new `AgentDeviceRuleTest` covers both providers, each one alone, not installed (listed with its condition), no device provider, the MCP fields, physical devices, the three forbidden commands, the empty selector and the precedence over its skills
- [ ] 1.3 Look for `agent-device` with `findExecutable` in the workflow context of `TaxilaneCli.kt`, only when a device provider is declared, keeping the file under its cap. Verify: `GuideCommandsTest`, with a fake lookup, covers `taxilane guide resources` with it installed and missing, and asserts that no `agent-device` command runs
- [ ] 1.4 Document the rule and the Simlock paragraph in a new section of `docs/guide/providers.md` and its Spanish page. Verify: `mkdocs build --strict` passes and the links to both tools open

## 2. Session context

- [ ] 2.1 Add to the devices line the selector for `agent-device open` and the three commands never to run. Verify: `SessionStartDigestTest` covers both platforms, each one alone, not installed, no device provider and no mention of physical devices, and every provider with both tools installed still fits eleven lines
- [ ] 2.2 Cover the `SessionStart` hook end to end in the CLI. Verify: a session-start test with a fake lookup shows the agent-device parts when installed and none when missing
- [ ] 2.3 Add agent-device to `docs/agents.md` (the line on the device tools and the summary of the session context) and its Spanish page. Verify: `mkdocs build --strict` passes

## 3. Integration

- [ ] 3.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet test against `origin/develop` through the build turn. Verify: everything passes, with `core` and `cli` at 100% of lines and no cap or baseline raised
- [ ] 3.2 Run the built CLI's `guide resources` and `hook session-start` in a scratch repository that declares both providers, with an empty stand-in file named `agent-device` first on the `PATH`. Verify: both outputs match the spec, and neither mentions agent-device without the stand-in

## Workflow follow-up

- Run the code review on the uncommitted change and fix what holds up.
- Archive the change in this branch, before opening the pull request.
- When archiving, update `docs/roadmap.md` and `docs/roadmap.es.md` as design.md says.
- Open the pull request against `develop`, assigned to CiroFeliu.
