# Proposal

Issue: #389 (https://github.com/CiroFeliu/Taxilane/issues/389)

## Why

The session-start context is capped at twelve lines, but the cap's test uses a worktree that leaves out the node, python, custom pools and Google `android` CLI rules. A worktree that declares every provider gets 15 lines: precedence, keep-branch, open-session, messages, emulator, android-cli, simulator, flutter, node, python, custom-pools, desktop-app, build-turn, cleanup and the guide pointer. Some lines are long too: the emulator rule is about 650 characters and the simulator rule about 330. Every session in such a repository pays that context before its first action.

## What Changes

- The emulator, `android` CLI, simulator and Flutter device rules leave the session start as separate lines and become one short devices line. It carries only what is needed before acting (start the device with `taxilane emulator start` or `taxilane simulator start`, `--wait` in the background for a full pool, pass the device explicitly, never start emulators outside the pool, never run `adb kill-server`) and points to `taxilane guide resources` for the rest. It names only the parts that apply to the repository's providers.
- The node and python rules, and Flutter's `pub get`, become one dependencies line.
- The cap's test uses a context that declares every provider, Google's `android` CLI and custom pools, so the cap can't be broken unnoticed: eleven lines in that context.
- `taxilane guide resources` keeps every rule in full, unchanged.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `agent-workflow-guide`: new requirement: the session context fits twelve lines in any context, with the device and dependency rules grouped into one line each.
- `emulator-provider`: the session start carries the emulator rule in the devices line; the serial and the full rule are in the guide.
- `device-capacity-wait`: the session start mentions `--wait` for a full pool once, in the devices line.
- `android-cli-integration`: the session start tells the agent to pass `--device "$ANDROID_SERIAL"` to `android` and never to use `android emulator`; the list of commands is in the guide.
- `flutter-provider`: the session start says to pass the device with `-d` and never use `flutter emulators --launch` in the devices line, and to run `flutter pub get` in the dependencies line; the full rule is in the guide.

## Impact

- `core/src/main/kotlin/dev/taxilane/domain/model/WorkflowRules.kt`, a new `SessionStartDigest.kt` next to it, and the rule texts in `NodeDependencies.kt` and `PythonEnvironment.kt`.
- `WorkflowRulesTest`, `AndroidCliRuleTest`, `NodeWorkflowRuleTest`, `PythonWorkflowRuleTest` and a new `SessionStartDigestTest`.
- `docs/agents.md` and `docs/agents.es.md`, where they describe the session-start context.
- No change to the CLI, the hooks' configuration or `taxilane guide`.
