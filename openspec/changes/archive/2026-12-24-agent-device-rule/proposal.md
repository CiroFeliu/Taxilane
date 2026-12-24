# Proposal

## Why

[agent-device](https://github.com/callstack/agent-device) lets agents drive apps on emulators, simulators and phones. Without `--serial` or `--udid` it prefers a virtual device that is already booted: when only one is, it uses it even if it belongs to another worktree, and when several are, it fails with `AMBIGUOUS_MATCH` ([device selection](https://github.com/callstack/agent-device/blob/17b98ad60ae49e2bff0d54cece28c95eff73928e/website/docs/docs/commands.md)). It doesn't read `ANDROID_SERIAL` or `IOS_SIMULATOR_UDID`, so the device Taxilane gives each worktree never reaches it unless the agent passes it.

## What Changes

- When `agent-device` is on the `PATH` and the repository declares the `emulator` or `ios-simulator` provider, `taxilane guide resources` gets a rule that tells agents to:
  - start the worktree's device first with `taxilane emulator start` or `taxilane simulator start`;
  - always pass `--serial "$ANDROID_SERIAL"` or `--udid "$IOS_SIMULATOR_UDID"` when opening a session;
  - pass `TAXILANE_ANDROID_DEVICE_SERIAL` or `TAXILANE_IOS_DEVICE_UDID` instead on a physical device taken with `taxilane device acquire`;
  - never run `agent-device boot`, `agent-device shutdown` or `agent-device close --shutdown`, which act outside Taxilane's pools.
- The devices line of the `SessionStart` context gets the same in short: the selector to pass and the commands not to run. Physical devices stay only in the guide, as today.
- The rule names only the platforms the repository declares.
- The documentation explains the rule, and how to live with [Simlock](https://github.com/callstackincubator/simlock): whoever prefers it leaves the `emulator` and `ios-simulator` providers undeclared, with a single device allocator per machine.
- The roadmap drops the study of both tools and lowers the priority of choosing between a physical and a virtual device automatically.

## Capabilities

### New Capabilities

- `agent-device-integration`: when Taxilane considers agent-device installed, and what it tells agents so they use it only on their worktree's device.

### Modified Capabilities

- `agent-workflow-guide`: the devices line of the session context also covers agent-device, still within the twelve lines.

## Impact

- `core`: a workflow condition, a context field and a rule in `WorkflowRules`, its text in a file of its own, and the devices line in `SessionStartDigest`.
- `cli`: the workflow context looks for `agent-device` on the `PATH`.
- `docs`: the providers guide, the agents page and the roadmap, in English and Spanish.
- No new command, setting, dependency or change in the desktop app. Taxilane never runs `agent-device`.
