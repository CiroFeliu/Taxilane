# Proposal

Issue: #522.

## Why

Some constructor defaults turn a forgotten argument into a feature that is off, with no error: an engine without the Herdr app, a composition that loses its warnings, a runner that takes the focus. Nothing is wrong today, because the app and the command line pass what they need, but #521 was this same mistake: a lookup whose default was "none" and that nobody passed.

## What Changes

- The engine's ports have no defaults, and neither does where the engine reports its diagnostics: forgetting one doesn't compile.
- The agent launchers and runners require everything that decides what a launch does: whether it takes the focus, the shell, the start timeout, the session naming and the devices to show.
- The factory passes Orca the shell and the start timeout it already passes to the other two runners. Both have the same value today, so nothing changes for whoever uses the app or the command line.
- A new architecture rule rejects a default in those constructors. The few harmless ones left are listed with a count that only goes down, also against the base branch.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `architecture-rules`: the constructors the engine is assembled from have no defaults, and their listed counts never grow against the base branch.

## Impact

- `core`: `EnginePorts`, `EngineOptions`, `TaxilaneEngine`, the three launchers, the three runners, `AgentRunnerFactory`, and the Herdr use cases that defaulted to a launcher.
- `core`'s test fixtures and the tests of `core`, `cli` and `desktopApp` that build an engine or a launcher.
- Architecture tests, and `docs/architecture/overview.md` in English and Spanish. No new dependencies.
