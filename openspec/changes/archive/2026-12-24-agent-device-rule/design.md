# Design

## Context

See proposal.md for the motivation. The precedent is the archived `android-cli` change: a tool found on the `PATH`, a rule in the guide and a part of the session's devices line.

Facts about agent-device, read in its documentation and source at commit `17b98ad` (2026-12-23; latest release on npm, 0.22.11). Nothing was installed or run:

- `--serial` selects an Android device and `--udid` an Apple one. The implicit session is per worktree and platform; without `--platform` it is a single `default` one. Commands inside a session use the session's device, and a selector that names another one is refused.
- With no selector, it prefers virtual over physical and booted over offline devices. A tie fails with `AMBIGUOUS_MATCH`.
- An empty selector counts as none: the argument parser accepts `--serial ""` and device resolution skips an empty value. So `--serial "$ANDROID_SERIAL"` before the emulator is started falls back to whatever device is booted.
- `ANDROID_SERIAL` appears only in its tests, scripts, workflows and notes, and `IOS_SIMULATOR_UDID` nowhere.
- A plain `close` stops only a device its own `open` booted. `close --shutdown` stops it whoever booted it, and `boot` and `shutdown` act on any device.
- Its MCP server exposes the same commands as tools with `serial` and `udid` fields, where a shell variable isn't expanded.
- Its agent skills start with `agent-device open <app>`, without a selector.

## Goals / Non-Goals

**Goals:**

- An agent that uses agent-device in a repository with devices from Taxilane opens it on its worktree's device.
- The session context stays within its lines and says nothing about agent-device where it doesn't apply.

**Non-Goals:**

- Enforcing the device. The rule is advice, like the one for Google's `android` CLI.
- Exporting `AGENT_DEVICE_ANDROID_DEVICE_ALLOWLIST`. It only covers Android, and how it behaves with a daemon shared between worktrees is unknown. It goes to the roadmap as a follow-up.
- Using Simlock as the source of Taxilane's devices.
- Reporting agent-device in `taxilane doctor`, a command or preference for it, or reading its version.
- Rules about agent-device in repositories without the emulator or iOS simulator provider: Taxilane gives them no device to point to.

## Decisions

### Detection with the CLI's executable lookup, without a new port

`TaxilaneCli` already receives `findExecutable`, which searches the `PATH` and knows Windows' extensions. The workflow context asks it for `agent-device` when a device provider is declared. No process is started, so the hook doesn't slow down.

Alternative rejected: a port like `AndroidCli`. That one exists because Taxilane also reads the version and shows it in three places. Here only presence matters.

A server configured as `npx agent-device mcp` without a global install isn't detected. Reading each agent's MCP configuration for it isn't worth its cost; the documentation says the rule depends on the `PATH`.

### One rule that adapts to the declared platforms

A new `WorkflowCondition.AGENT_DEVICE` holds when the repository declares the emulator or the iOS simulator provider and `agentDeviceInstalled` is true. The text is built in `AgentDeviceRuleText.kt` from which providers are declared, as the Flutter rule does, so an Android repository never reads about `--udid`. `taxilane guide --plain` prints both platforms. Elsewhere the rule is left out when it doesn't apply, instead of being listed as not applicable: it names physical devices, which `agent-workflow-guide` keeps out of the guide of a backend repository, and the physical device rule does the same. `WorkflowRules.kt` (345 of 400 lines) only gains the entry.

With both platforms declared, the selectors carry `--platform` too. agent-device keeps one implicit session per platform in each worktree, and one shared by every command without `--platform`, so without it a second `open` for the other platform would join the first session and be refused. With one platform it isn't needed.

The variable can be empty right after the start: Claude's shell gets it before its next command, and other agents' shells never do. So the rule and the devices line say never to pass it empty and point to `taxilane env`, which reads the device the worktree holds at that moment.

### The session context gets the short version, without physical devices

The devices line gains two parts: the selector for `agent-device open` in the list of devices to pass explicitly, and the three commands never to run. An agent may use agent-device before reading the guide, so both have to be there from the start.

Physical devices are only in the guide. `agent-workflow-guide` already requires the session context to have no rule about them, since few tasks need one, and this change keeps that.

### Documentation

`docs/guide/providers.md` gets a section after "Physical devices", because the rule covers both providers and phones: the rule, what it depends on, and a paragraph on Simlock. That paragraph says to leave `emulator` and `ios-simulator` undeclared, that Taxilane keeps handling the rest, and to use one allocator per machine because Taxilane's limits don't count devices another tool starts. Without those providers there is no agent-device rule either, which is right: the device is then Simlock's. `docs/agents.md` gets a line next to the one on the `android` CLI.

### Roadmap

Edited when archiving, in both languages, one sentence per line:

- Remove the bullet that studies agent-device and Simlock.
- Move "Preferring a physical device or a virtual one automatically" from the physical device follow-ups to the last bullet of the same section. Not to "Later", whose introduction gives a reason that doesn't fit it.
- Add two follow-ups: the Android allowlist, and checking the rule with agent-device in real use.

## Risks / Trade-offs

- [The agent ignores the rule] → Nothing gets worse than today. The allowlist follow-up would be a real limit on Android.
- [The variable is empty because the device wasn't started or was released] → The rule says to start the device first, that an empty selector counts as none and that `taxilane env` prints the value.
- [agent-device changes its options; it releases almost daily] → The text is in one file. The options are checked again against its current documentation before the pull request.
- [None of this was tested with the real tool] → Tests cover detection and text with fakes. The behaviour described comes from its documentation and source, and checking it in use is a roadmap follow-up.
- [The devices line gets longer] → It only grows where agent-device is installed and a device provider is declared, and the line count doesn't change.
